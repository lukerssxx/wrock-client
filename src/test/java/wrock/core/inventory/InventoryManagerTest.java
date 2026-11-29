package wrock.core.inventory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InventoryManagerTest {
    final List<InventoryClick> log = new ArrayList<>();
    boolean canAct = true;
    final InventoryManager im = new InventoryManager(new InventoryManager.Executor() {
        @Override public boolean canAct() { return canAct; }
        @Override public void click(InventoryClick click) { log.add(click); }
    });

    @Test
    void highestPriorityFirstThenFifo() {
        im.setDelayTicks(0);
        im.submit("armor", 1, List.of(InventoryClick.quickMove(10)));
        im.submit("totem", 10, List.of(InventoryClick.swapWithOffhand(20)));
        im.submit("pot", 1, List.of(InventoryClick.swapWithHotbar(30, 2)));
        assertEquals("totem", im.tick());
        assertEquals("armor", im.tick());
        assertEquals("pot", im.tick());
        assertNull(im.tick());
        assertEquals(List.of(20, 10, 30), log.stream().map(InventoryClick::slot).toList());
    }

    @Test
    void oneTaskPerOwnerReplaces() {
        im.submit("totem", 5, List.of(InventoryClick.swapWithOffhand(20)));
        im.submit("totem", 5, List.of(InventoryClick.swapWithOffhand(21)));
        assertEquals(1, im.pending());
        im.tick();
        assertEquals(21, log.get(0).slot());
    }

    @Test
    void taskClicksRunAtomicallyInOrder() {
        im.submit("sort", 1, List.of(InventoryClick.pickup(9), InventoryClick.pickup(10), InventoryClick.pickup(9)));
        im.tick();
        assertEquals(List.of(9, 10, 9), log.stream().map(InventoryClick::slot).toList());
    }

    @Test
    void delayBetweenTasks() {
        im.setDelayTicks(2);
        im.submit("a", 1, List.of(InventoryClick.pickup(9)));
        im.submit("b", 1, List.of(InventoryClick.pickup(10)));
        assertEquals("a", im.tick());
        assertNull(im.tick());
        assertNull(im.tick());
        assertTrue(im.isBusy());
        assertEquals("b", im.tick());
    }

    @Test
    void waitsWhileBlockedAndExpiresStaleTasks() {
        canAct = false;
        im.submit("a", 1, List.of(InventoryClick.pickup(9)));
        for (int i = 0; i < 5; i++) {
            assertNull(im.tick());
        }
        assertTrue(im.isPending("a"));
        for (int i = 0; i < InventoryManager.DEFAULT_TTL_TICKS; i++) {
            im.tick();
        }
        assertFalse(im.isPending("a"), "stale task dropped");
        canAct = true;
        assertNull(im.tick());
        assertTrue(log.isEmpty());
    }

    @Test
    void cancelAndClear() {
        im.submit("a", 1, List.of(InventoryClick.pickup(9)));
        im.submit("b", 1, List.of(InventoryClick.pickup(9)));
        im.cancel("a");
        assertFalse(im.isPending("a"));
        im.clear();
        assertEquals(0, im.pending());
        assertFalse(im.submit("c", 1, List.of()));
    }

    @Test
    void clickValidation() {
        assertThrows(IllegalArgumentException.class, () -> InventoryClick.pickup(46));
        assertThrows(IllegalArgumentException.class, () -> InventoryClick.swapWithHotbar(9, 9));
        assertEquals(40, InventoryClick.swapWithOffhand(9).button());
        assertEquals(36, InventoryClick.hotbarSlot(0));
        assertEquals(44, InventoryClick.hotbarSlot(8));
    }
}
