package wrock.core.combat;

/**
 * Explosion damage as vanilla 1.21.11 computes it, step by step, as plain math so AutoCrystal,
 * AnchorAura and BedAura can rank positions and the formulas are unit-tested.
 *
 * <ol>
 *   <li>{@link #raw}: {@code ExplosionDamageCalculator.getEntityDamageAmount}.</li>
 *   <li>{@link #difficulty}: {@code Player.hurtServer} scaling (players only).</li>
 *   <li>{@link #afterArmor}: {@code CombatRules.getDamageAfterAbsorb} (without the server-only
 *   enchanted-weapon branch, which explosions don't have).</li>
 *   <li>{@link #afterResistance} and {@link #afterProtection}: the Resistance effect and the
 *   protection-enchantment EPF ({@code CombatRules.getDamageAfterMagicAbsorb}).</li>
 * </ol>
 * The exposure fraction comes from vanilla's own {@code ServerExplosion.getSeenPercent}.
 */
public final class ExplosionDamage {
    public static final float CRYSTAL_POWER = 6;
    public static final float ANCHOR_POWER = 5;
    public static final float BED_POWER = 5;

    private ExplosionDamage() {
    }

    /** @param distance from the explosion center to the entity's position (feet) */
    public static double raw(double power, double distance, double exposure) {
        double diameter = power * 2;
        double scaled = distance / diameter;
        if (scaled > 1) {
            return 0;
        }
        double impact = (1 - scaled) * exposure;
        return (impact * impact + impact) / 2.0 * 7.0 * diameter + 1.0;
    }

    /** @param difficulty 0 peaceful, 1 easy, 2 normal, 3 hard */
    public static double difficulty(double damage, int difficulty) {
        return switch (difficulty) {
            case 0 -> 0;
            case 1 -> Math.min(damage / 2.0 + 1.0, damage);
            case 3 -> damage * 3.0 / 2.0;
            default -> damage;
        };
    }

    public static double afterArmor(double damage, double armor, double toughness) {
        double i = 2.0 + toughness / 4.0;
        double j = Math.max(armor * 0.2, Math.min(20.0, armor - damage / i));
        return damage * (1.0 - j / 25.0);
    }

    /** @param level Resistance amplifier + 1 (0 = no effect) */
    public static double afterResistance(double damage, int level) {
        return level <= 0 ? damage : Math.max(0, damage * (25 - level * 5) / 25.0);
    }

    /** @param epf total enchantment protection factor (Protection 1/level, Blast Protection 2/level) */
    public static double afterProtection(double damage, int epf) {
        double h = Math.max(0, Math.min(20, epf));
        return damage * (1.0 - h / 25.0);
    }

    /** All of the above in vanilla's order. */
    public static double total(double power, double distance, double exposure, boolean player, int difficulty,
                               double armor, double toughness, int resistance, int epf) {
        double d = raw(power, distance, exposure);
        if (player) {
            d = difficulty(d, difficulty);
        }
        d = afterArmor(d, armor, toughness);
        d = afterResistance(d, resistance);
        return afterProtection(d, epf);
    }
}
