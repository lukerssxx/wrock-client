package wrock.core.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.function.Predicate;

/**
 * Small, shared combat actions on the real game, so modules agree on how to attack, find items,
 * swap the hotbar and place blocks. Everything goes through vanilla's own
 * {@code MultiPlayerGameMode} paths (the same packets a mouse click sends). Client thread only.
 */
public final class Combat {
    /** Hotbar slots are 0-8; main inventory 9-35. */
    public static final int HOTBAR_SIZE = 9;
    public static final int INVENTORY_SIZE = 36;

    private Combat() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** @return whether the attack cooldown is at least {@code threshold} (0-1) charged */
    public static boolean attackReady(float threshold) {
        LocalPlayer p = mc().player;
        return p != null && p.getAttackStrengthScale(0.5f) >= threshold;
    }

    /** Attacks like a left click: the attack packet (after any hotbar change is sent) plus a swing. */
    public static void attack(Entity target) {
        Minecraft mc = mc();
        if (mc.player == null || mc.gameMode == null) {
            return;
        }
        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    /** @return the first hotbar slot whose stack matches, or -1 */
    public static int findHotbar(Predicate<ItemStack> match) {
        LocalPlayer p = mc().player;
        if (p == null) {
            return -1;
        }
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            if (match.test(p.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    /** @return the first main-inventory slot (9-35) whose stack matches, or -1 */
    public static int findInventory(Predicate<ItemStack> match) {
        LocalPlayer p = mc().player;
        if (p == null) {
            return -1;
        }
        for (int i = HOTBAR_SIZE; i < INVENTORY_SIZE; i++) {
            if (match.test(p.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    /** Container slot id (inventory menu numbering) of an inventory index 0-35. */
    public static int menuSlot(int inventoryIndex) {
        return inventoryIndex < HOTBAR_SIZE ? 36 + inventoryIndex : inventoryIndex;
    }

    public static boolean isSword(ItemStack s) { return s.is(ItemTags.SWORDS); }
    public static boolean isAxe(ItemStack s) { return s.is(ItemTags.AXES); }
    public static boolean isMace(ItemStack s) { return s.is(Items.MACE); }

    /** @return main-hand attack damage of a stack: attribute modifiers on a base of 1, plus Sharpness */
    public static double attackDamage(ItemStack stack) {
        ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        double damage = mods.compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
        int sharp = enchantLevel(Enchantments.SHARPNESS, stack);
        return damage + (sharp > 0 ? 0.5 * sharp + 0.5 : 0);
    }

    /** @return attacks per second with a stack (vanilla base speed 4) */
    public static double attackSpeed(ItemStack stack) {
        ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return mods.compute(Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND);
    }

    /** @return the enchantment level on a stack (0 if absent or not in this world's registry) */
    public static int enchantLevel(ResourceKey<Enchantment> key, ItemStack stack) {
        Minecraft mc = mc();
        if (mc.level == null || stack.isEmpty()) {
            return 0;
        }
        return mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key)
                .map(h -> EnchantmentHelper.getItemEnchantmentLevel((Holder<Enchantment>) h, stack)).orElse(0);
    }

    /** @return the explosion EPF of an entity's armor (Protection 1 per level, Blast Protection 2), capped at 20 */
    public static int blastEpf(LivingEntity e) {
        int epf = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = e.getItemBySlot(slot);
            epf += enchantLevel(Enchantments.PROTECTION, s) + 2 * enchantLevel(Enchantments.BLAST_PROTECTION, s);
        }
        return Math.min(20, epf);
    }

    /** @return explosion damage {@code target} would take from a blast of {@code power} at {@code center} */
    public static double explosionDamage(LivingEntity target, Vec3 center, float power) {
        Minecraft mc = mc();
        if (mc.level == null) {
            return 0;
        }
        double dist = Math.sqrt(target.distanceToSqr(center));
        if (dist > power * 2) {
            return 0;
        }
        double exposure = net.minecraft.world.level.ServerExplosion.getSeenPercent(center, target);
        int resistance = target.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE)
                ? target.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE).getAmplifier() + 1 : 0;
        return ExplosionDamage.total(power, dist, exposure, target instanceof net.minecraft.world.entity.player.Player,
                mc.level.getDifficulty().getId(), target.getArmorValue(),
                target.getAttributeValue(Attributes.ARMOR_TOUGHNESS), resistance, blastEpf(target));
    }

    /**
     * A hotbar swap that can be undone. {@link #swap} selects a slot (the change reaches the
     * server with the next action, via {@code ensureHasSentCarriedItem}); {@link #restore} puts
     * the original slot back.
     */
    public static final class HotbarSwap {
        private int previous = -1;

        /** @return true if the slot is now selected */
        public boolean swap(int slot) {
            LocalPlayer p = mc().player;
            if (p == null || slot < 0 || slot >= HOTBAR_SIZE) {
                return false;
            }
            int current = p.getInventory().getSelectedSlot();
            if (current != slot) {
                if (previous < 0) {
                    previous = current;
                }
                p.getInventory().setSelectedSlot(slot);
            }
            return true;
        }

        public boolean isSwapped() { return previous >= 0; }

        public void restore() {
            LocalPlayer p = mc().player;
            if (p != null && previous >= 0) {
                p.getInventory().setSelectedSlot(previous);
            }
            previous = -1;
        }
    }

    /** @return whether a block could be placed at {@code pos} (replaceable and no entity in the way) */
    public static boolean canPlace(BlockPos pos, BlockState state) {
        Minecraft mc = mc();
        return mc.level != null && mc.level.getBlockState(pos).canBeReplaced()
                && mc.level.isUnobstructed(state, pos, CollisionContext.empty());
    }

    /**
     * Places the held block at {@code pos} by clicking the face of a solid neighbor, exactly like
     * a right click.
     *
     * @return whether a click was sent
     */
    public static boolean place(BlockPos pos, InteractionHand hand) {
        Minecraft mc = mc();
        if (mc.level == null || mc.player == null || mc.gameMode == null) {
            return false;
        }
        for (Direction d : Direction.values()) {
            BlockPos neighbor = pos.relative(d);
            BlockState ns = mc.level.getBlockState(neighbor);
            if (ns.canBeReplaced()) {
                continue;
            }
            Direction face = d.getOpposite();
            Vec3 hit = Vec3.atCenterOf(neighbor).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            mc.gameMode.useItemOn(mc.player, hand, new BlockHitResult(hit, face, neighbor, false));
            mc.player.swing(hand);
            return true;
        }
        return false;
    }

    /** Right-clicks a block face (interact: charge an anchor, sleep in a bed). */
    public static void interact(BlockPos pos, Direction face, InteractionHand hand) {
        Minecraft mc = mc();
        if (mc.player == null || mc.gameMode == null) {
            return;
        }
        Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, hand, new BlockHitResult(hit, face, pos, false));
        mc.player.swing(hand);
    }
}
