package org.example;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Timeout;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 tests for ProductStock.
 * يغطي: الإنشاء، addStock, reserve/release, shipReserved, removeDamaged,
 * isReorderNeeded, updateReorderThreshold, updateMaxCapacity.
 */
@DisplayName("ProductStock core behavior tests")
class ProductStockTest {

    private ProductStock stock;

    // ---------- Lifecycle methods ----------

    @BeforeAll
    static void beforeAll() {
        System.out.println(">> @BeforeAll - Runs once before all tests");
    }

    @BeforeEach
    void setUp() {
        // هذا الـ object الأساسي اللي بنشتغل عليه في معظم التستات
        stock = new ProductStock("P-100", "WH-1-A3", 10, 3, 100);
        System.out.println(">> @BeforeEach - New ProductStock created");
    }

    @AfterEach
    void tearDown() {
        System.out.println(">> @AfterEach - Test finished");
    }

    @AfterAll
    static void afterAll() {
        System.out.println(">> @AfterAll - Runs once after all tests");
    }

    // ---------- Constructor tests ----------

    @Nested
    @DisplayName("Construction tests")
    class ConstructionTests {

        @Test
        @Tag("sanity")
        @DisplayName("Valid constructor creates object correctly")
        void validConstructorCreatesObject() {
            ProductStock ps = new ProductStock("P-1", "LOC-1", 5, 2, 10);

            assertAll("constructor",
                    () -> assertEquals("P-1", ps.getProductId()),
                    () -> assertEquals("LOC-1", ps.getLocation()),
                    () -> assertEquals(5, ps.getOnHand()),
                    () -> assertEquals(0, ps.getReserved()),
                    () -> assertEquals(2, ps.getReorderThreshold()),
                    () -> assertEquals(10, ps.getMaxCapacity())
            );
        }

        @Test
        @DisplayName("Constructor rejects null or blank productId")
        void constructorInvalidProductId() {
            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock(null, "LOC", 0, 0, 10)
            );

            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("   ", "LOC", 0, 0, 10)
            );
        }

        @Test
        @DisplayName("Constructor rejects null or blank location")
        void constructorInvalidLocation() {
            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", null, 0, 0, 10)
            );

            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", "   ", 0, 0, 10)
            );
        }

        @Test
        @DisplayName("Constructor rejects negative initialOnHand or threshold or invalid capacity")
        void constructorInvalidNumbers() {
            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", "LOC", -1, 0, 10)
            );

            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", "LOC", 0, -1, 10)
            );

            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", "LOC", 0, 0, 0)
            );

            assertThrows(IllegalArgumentException.class, () ->
                    new ProductStock("P", "LOC", 11, 0, 10)  // initialOnHand > maxCapacity
            );
        }
    }

    // ---------- addStock tests ----------

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 90})
    @Tag("regression")
    @DisplayName("addStock adds positive amounts without exceeding maxCapacity")
    void addStockValidAmounts(int amountToAdd) {
        // initial onHand = 10, maxCapacity = 100
        assertDoesNotThrow(() -> stock.addStock(amountToAdd));
        assertTrue(stock.getOnHand() >= 10);
        assertTrue(stock.getOnHand() <= 100);
    }

    @Test
    @DisplayName("addStock rejects non-positive amount")
    void addStockInvalidAmount() {
        assertThrows(IllegalArgumentException.class, () -> stock.addStock(0));
        assertThrows(IllegalArgumentException.class, () -> stock.addStock(-5));
    }

    @Test
    @DisplayName("addStock cannot exceed maxCapacity (boundary error)")
    void addStockBeyondCapacity() {
        // onHand = 10, maxCapacity = 100 -> نضيف 91 = 101 > 100
        assertThrows(IllegalStateException.class, () -> stock.addStock(91));
    }

    // ---------- reserve & releaseReservation tests ----------

    @Test
    @DisplayName("reserve decreases available and increases reserved")
    void reserveValidAmount() {
        // onHand = 10, reserved = 0, available = 10
        stock.reserve(4);

        assertAll(
                () -> assertEquals(4, stock.getReserved()),
                () -> assertEquals(6, stock.getAvailable())
        );
    }

    @Test
    @DisplayName("reserve throws when amount > available")
    void reserveMoreThanAvailable() {
        assertThrows(IllegalStateException.class, () -> stock.reserve(11));
    }

    @Test
    @DisplayName("reserve rejects non-positive amount")
    void reserveInvalidAmount() {
        assertThrows(IllegalArgumentException.class, () -> stock.reserve(0));
        assertThrows(IllegalArgumentException.class, () -> stock.reserve(-3));
    }

    @Test
    @DisplayName("releaseReservation decreases reserved correctly")
    void releaseReservationValid() {
        stock.reserve(5);        // reserved = 5
        stock.releaseReservation(3);

        assertAll(
                () -> assertEquals(2, stock.getReserved()),
                () -> assertEquals(8, stock.getAvailable())  // onHand 10, reserved 2 → available 8
        );
    }

    @Test
    @DisplayName("releaseReservation cannot release more than reserved")
    void releaseReservationTooMuch() {
        stock.reserve(4);         // reserved = 4
        assertThrows(IllegalStateException.class, () -> stock.releaseReservation(5));
    }

    // ---------- shipReserved tests ----------

    @Test
    @DisplayName("shipReserved reduces both onHand and reserved")
    void shipReservedValid() {
        stock.reserve(6);    // onHand = 10, reserved = 6
        stock.shipReserved(4);

        assertAll(
                () -> assertEquals(6, stock.getOnHand()),  // 10 - 4
                () -> assertEquals(2, stock.getReserved()), // 6 - 4
                () -> assertEquals(4, stock.getAvailable()) // 6 - 2
        );
    }

    @Test
    @DisplayName("shipReserved cannot ship more than reserved")
    void shipReservedMoreThanReserved() {
        stock.reserve(3);
        assertThrows(IllegalStateException.class, () -> stock.shipReserved(4));
    }

    // ---------- removeDamaged tests ----------

    @Test
    @DisplayName("removeDamaged reduces onHand and keeps invariants")
    void removeDamagedValid() {
        stock.reserve(5);        // onHand = 10, reserved = 5
        stock.removeDamaged(3);  // onHand → 7

        assertAll(
                () -> assertEquals(7, stock.getOnHand()),
                () -> assertTrue(stock.getReserved() <= stock.getOnHand())
        );
    }

    @Test
    @DisplayName("removeDamaged cannot remove more than onHand")
    void removeDamagedTooMuch() {
        assertThrows(IllegalStateException.class, () -> stock.removeDamaged(11));
    }

    // ---------- reorder logic tests ----------

    @Test
    @DisplayName("isReorderNeeded true when available < threshold")
    void reorderNeededWhenBelowThreshold() {
        // threshold = 3, available = 10
        stock.reserve(8);  // now available = 2 < 3
        assertTrue(stock.isReorderNeeded());
    }

    @Test
    @DisplayName("isReorderNeeded false when available >= threshold")
    void reorderNotNeededWhenEnoughStock() {
        assertFalse(stock.isReorderNeeded());
    }

    // ---------- updateReorderThreshold & updateMaxCapacity tests ----------

    @Test
    @DisplayName("updateReorderThreshold accepts valid values and rejects invalid ones")
    void updateReorderThresholdTest() {
        assertDoesNotThrow(() -> stock.updateReorderThreshold(0));
        assertDoesNotThrow(() -> stock.updateReorderThreshold(50));

        assertThrows(IllegalArgumentException.class, () -> stock.updateReorderThreshold(-1));
        assertThrows(IllegalArgumentException.class, () -> stock.updateReorderThreshold(101)); // > maxCapacity
    }

    @Test
    @DisplayName("updateMaxCapacity cannot be less than current onHand")
    void updateMaxCapacityTooSmall() {
        // onHand = 10
        assertThrows(IllegalStateException.class, () -> stock.updateMaxCapacity(5));
    }

    @Test
    @DisplayName("updateMaxCapacity adjusts reorderThreshold if > new capacity")
    void updateMaxCapacityAdjustsThreshold() {
        stock.updateReorderThreshold(50);
        stock.updateMaxCapacity(30);

        assertEquals(30, stock.getMaxCapacity());
        assertEquals(30, stock.getReorderThreshold()); // تم ضبطها للـ maxCapacity الجديد
    }

    // ---------- Timeout example ----------

    @Test
    @Timeout(1) // لازم يخلص خلال ثانية
    @DisplayName("Simple operation with timeout")
    void simpleTimeoutTest() {
        stock.addStock(5);
        assertEquals(15, stock.getOnHand());
    }

    // ---------- Disabled test (future feature) ----------

    @Test
    @Disabled("Future feature: multi-location stock handling")
    @DisplayName("Future feature: support multiple locations for same product")
    void futureFeatureTest() {
        //TODO: to be implemented in the future
    }
}
