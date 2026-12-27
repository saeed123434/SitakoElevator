package com.sitakoelevator;

import com.sitakoelevator.animation.ElevatorRideManager;
import com.sitakoelevator.manager.ElevatorManager;
import com.sitakoelevator.model.ElevatorFloor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SitakoElevatorTest {

    @Test
    void shaftAutoLinksVerticallyAndResolvesNextUpDown(@TempDir Path tmp) {
        File storage = new File(tmp.toFile(), "elevators.yml");
        ElevatorManager mgr = new ElevatorManager(null, storage);

        ElevatorFloor f3 = mgr.addOrUpdateFloor("world", 10, 90, 20, "Rooftop VIP", "Panoramic view|Free cookies", "NETHER_STAR");
        ElevatorFloor f1 = mgr.addOrUpdateFloor("world", 10, 64, 20, "Lobby Spawn", "Main server hub", "EMERALD_BLOCK");
        ElevatorFloor f2 = mgr.addOrUpdateFloor("world", 10, 76, 20, "Server Shop", "Buy & sell items", "GOLD_BLOCK");
        // Different shaft
        mgr.addOrUpdateFloor("world", 50, 64, 20, "Mines Entry", "Mining area", "DIAMOND_PICKAXE");

        assertEquals(2, mgr.getShaftCount());
        List<ElevatorFloor> shaft = mgr.getShaftFloors(f1);
        assertEquals(3, shaft.size());
        assertEquals(64, shaft.get(0).getY());
        assertEquals(76, shaft.get(1).getY());
        assertEquals(90, shaft.get(2).getY());

        assertEquals(1, mgr.getFloorNumber(f1));
        assertEquals(2, mgr.getFloorNumber(f2));
        assertEquals(3, mgr.getFloorNumber(f3));

        assertEquals(f2.getId(), mgr.getNextFloorUp(f1).getId());
        assertEquals(f3.getId(), mgr.getNextFloorUp(f2).getId());
        assertNull(mgr.getNextFloorUp(f3));

        assertNull(mgr.getNextFloorDown(f1));
        assertEquals(f1.getId(), mgr.getNextFloorDown(f2).getId());
        assertEquals(f2.getId(), mgr.getNextFloorDown(f3).getId());

        // Reload from YAML roundtrip
        ElevatorManager reloaded = new ElevatorManager(null, storage);
        reloaded.load();
        assertEquals(4, reloaded.getAllFloors().size());
        ElevatorFloor loadedShop = reloaded.getFloorAt("world", 10, 76, 20);
        assertNotNull(loadedShop);
        assertEquals("Server Shop", loadedShop.getName());
        assertEquals("Buy & sell items", loadedShop.getDescription());
        assertEquals("GOLD_BLOCK", loadedShop.getIconMaterial());

        // Remove middle floor -> next up from f1 jumps straight to f3!
        assertTrue(reloaded.removeFloor("world", 10, 76, 20));
        assertEquals(2, reloaded.getShaftFloors("world", 10, 20).size());
        assertEquals(90, reloaded.getNextFloorUp(reloaded.getFloorAt("world", 10, 64, 20)).getY());
    }

    @Test
    void easeInOutCubicAndRideDurationAreSmoothAndBounded() {
        assertEquals(0.0, ElevatorRideManager.easeInOutCubic(0.0), 1e-9);
        assertEquals(0.5, ElevatorRideManager.easeInOutCubic(0.5), 1e-9);
        assertEquals(1.0, ElevatorRideManager.easeInOutCubic(1.0), 1e-9);
        assertTrue(ElevatorRideManager.easeInOutCubic(0.25) < 0.25);
        assertTrue(ElevatorRideManager.easeInOutCubic(0.75) > 0.75);

        assertEquals(12, ElevatorRideManager.computeRideTicks(3, 0.75, 12, 45));
        assertEquals(45, ElevatorRideManager.computeRideTicks(120, 0.75, 12, 45));
        assertEquals(20, ElevatorRideManager.computeRideTicks(15, 0.75, 12, 45));
    }
}
