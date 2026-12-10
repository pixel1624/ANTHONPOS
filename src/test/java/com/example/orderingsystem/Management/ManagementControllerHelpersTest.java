package com.example.orderingsystem.Management;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ManagementControllerHelpersTest {

    @Test
    void quantityAxisBoundsStayFixedWhenEmpty() {
        double[] first = ManagementController.computeQuantityAxisBounds(0);
        double[] second = ManagementController.computeQuantityAxisBounds(0);
        double[] negative = ManagementController.computeQuantityAxisBounds(-5);

        assertArrayEquals(new double[]{ 10.0, 2.0 }, first);
        assertArrayEquals(first, second);
        assertArrayEquals(new double[]{ 10.0, 2.0 }, negative);
    }

    @Test
    void quantityAxisBoundsProduceCleanIntegerStepsForSales() {
        int[] samples = { 1, 3, 5, 10, 12, 27, 47, 100, 342, 1250 };
        for (int maxQty : samples) {
            double[] bounds = ManagementController.computeQuantityAxisBounds(maxQty);
            double upper = bounds[0];
            double tick  = bounds[1];

            assertTrue(upper > maxQty, "Upper bound should exceed maxQty=" + maxQty);
            assertTrue(tick >= 1.0, "Tick unit should be at least 1");
            assertEquals(Math.rint(tick), tick, "Tick unit should be an integer");
            assertEquals(Math.rint(upper), upper, "Upper bound should be an integer");
            assertEquals(0.0, upper % tick, 1e-9, "Upper bound should be a multiple of tickUnit");
            assertTrue(upper / tick <= 12.0, "Should produce a readable number of ticks");
        }
    }

    @Test
    void parsePackageRequirementQtyValidatesTypedValues() {
        assertEquals(1, ManagementController.parsePackageRequirementQty("1", 1, 50));
        assertEquals(12, ManagementController.parsePackageRequirementQty(" 12 ", 1, 50));
        assertEquals(50, ManagementController.parsePackageRequirementQty("50", 1, 50));

        assertNull(ManagementController.parsePackageRequirementQty(null, 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("", 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("   ", 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("0", 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("-2", 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("51", 1, 50));
        assertNull(ManagementController.parsePackageRequirementQty("abc", 1, 50));
    }
}
