package com.charge.reservation.owner

import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OwnerReservationFilterTest {

    private val today = LocalDate.of(2026, 11, 28)

    private val active = Reservation(
        id = "active",
        checkInDate = today.plusDays(1),
        checkOutDate = today.plusDays(4),
        status = ReservationStatus.CONFIRMED
    )

    private val past = active.copy(
        id = "past",
        checkInDate = today.minusDays(5),
        checkOutDate = today.minusDays(1)
    )

    private val cancelled = active.copy(
        id = "cancelled",
        status = ReservationStatus.CANCELLED
    )

    private val rejected = active.copy(
        id = "rejected",
        status = ReservationStatus.REJECTED
    )

    private val reservations = listOf(
        active, past, cancelled, rejected
    )

    @Test
    fun activeReservationsExcludePastAndCancelled() {
        assertEquals(
            listOf(active),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.ACTIVE,
                today
            )
        )
    }

    @Test
    fun pastReservationsExcludeCancelledAndActive() {
        assertEquals(
            listOf(past),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.PAST,
                today
            )
        )
    }

    @Test
    fun cancelledReservationsIncludeRejected() {
        assertEquals(
            listOf(cancelled, rejected),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.CANCELLED,
                today
            )
        )
    }

    @Test
    fun checkoutTodayIsPast() {
        val completed = active.copy(
            checkInDate = today.minusDays(2),
            checkOutDate = today
        )

        assertEquals(
            listOf(completed),
            OwnerReservationFilter.filter(
                listOf(completed),
                OwnerReservationCategory.PAST,
                today
            )
        )
    }

    @Test
    fun emptyReservationsReturnEmptyList() {
        OwnerReservationCategory.entries.forEach { category ->
            assertEquals(
                emptyList<Reservation>(),
                OwnerReservationFilter.filter(
                    emptyList(),
                    category,
                    today
                )
            )
        }
    }
}
