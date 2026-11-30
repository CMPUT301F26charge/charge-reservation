// User story: US 01.02.01 (#7) - As an entrant, I want to join the waiting list for a campsite lottery.
package com.charge.reservation.userstories.entrant

import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Tests when an entrant is allowed to join a lottery's waiting list:
 * only during open registration, only while space remains, and only once
 * per lottery (rejoining is allowed after withdrawing).
 */
class JoinWaitingListTest {

    private val now = Instant.parse("2027-06-01T12:00:00Z")

    private val lottery = Lottery(
        id = "lottery-1",
        campsiteIds = listOf("pine"),
        registrationStartAt = now.minusSeconds(3600),
        registrationEndAt = now.plusSeconds(3600),
        waitlistCapacity = 3
    )

    private fun participation(status: ParticipationStatus) = LotteryParticipation(
        lotteryId = lottery.id,
        entrantId = "entrant-1",
        status = status
    )

    @Test
    fun entrantCanJoinOpenLotteryWithSpace() {
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(lottery, null, 2, now))
    }

    @Test
    fun joinButtonIsEnabledAndLabelled() {
        assertTrue(LotteryButtonState.JOIN.enabled)
        assertEquals("Join lottery", LotteryButtonState.JOIN.label)
        assertFalse(LotteryButtonState.UNAVAILABLE.enabled)
    }

    @Test
    fun registrationOpeningInstantIsInclusive() {
        val atOpening = lottery.registrationStartAt!!
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(lottery, null, 0, atOpening))
    }

    @Test
    fun registrationClosingInstantIsExclusive() {
        val atClosing = lottery.registrationEndAt!!
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(lottery, null, 0, atClosing))
    }

    @Test
    fun cannotJoinBeforeRegistrationOpens() {
        val early = lottery.registrationStartAt!!.minusSeconds(1)
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(lottery, null, 0, early))
    }

    @Test
    fun cannotJoinWhenRegistrationTimesAreMissing() {
        val unset = lottery.copy(registrationStartAt = null, registrationEndAt = null)
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(unset, null, 0, now))
    }

    @Test
    fun cannotJoinFullWaitlist() {
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(lottery, null, 3, now))
    }

    @Test
    fun unlimitedWaitlistIsNeverFull() {
        val unlimited = lottery.copy(waitlistCapacity = null)
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(unlimited, null, 10_000, now))
    }

    @Test
    fun cannotJoinAfterTheDraw() {
        val drawn = lottery.copy(drawCompletedAt = now.minusSeconds(1))
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(drawn, null, 0, now))
    }

    @Test
    fun alreadyWaitingEntrantIsOfferedLeaveInsteadOfASecondJoin() {
        assertEquals(
            LotteryButtonState.LEAVE,
            lotteryButtonState(lottery, participation(ParticipationStatus.WAITING), 1, now)
        )
    }

    @Test
    fun withdrawnEntrantCanRejoin() {
        assertEquals(
            LotteryButtonState.JOIN,
            lotteryButtonState(lottery, participation(ParticipationStatus.WITHDRAWN), 0, now)
        )
    }

    @Test
    fun entrantWithAResultCannotJoinAgain() {
        val finished = listOf(
            ParticipationStatus.NOT_SELECTED,
            ParticipationStatus.INVITED,
            ParticipationStatus.DECLINED,
            ParticipationStatus.USED,
            ParticipationStatus.EXPIRED,
            ParticipationStatus.CANCELLED
        )

        for (status in finished) {
            assertEquals(
                "status $status",
                LotteryButtonState.UNAVAILABLE,
                lotteryButtonState(lottery, participation(status), 0, now)
            )
        }
    }

    @Test
    fun noLotteryMeansNothingToJoin() {
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(null, null, 0, now))
    }
}
