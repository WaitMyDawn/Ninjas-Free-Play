package yagen.waitmydawn.ninjas_free_play.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BulletFallProtectionTest {
    private static final MovementValues DEFAULTS = new MovementValues(MovementAttribute::defaultValue);
    private final MovementSession session = new MovementSession();
    private final MovementInput launch = new MovementInput(0, true, true, 0, -90);

    @Test void onlyAcceptedBulletsGrantTheDefaultBonus() {
        assertEquals(0, session.bulletSafeFallBonus(0));
        var ordinary = new MovementInput(0, false, true, 0, 0);
        assertEquals(JumpKind.GROUND, session.accept(ordinary, true, true, true, 0, DEFAULTS).jump());
        assertFalse(session.accept(launch, true, false, true, 1, DEFAULTS).processed());
        assertEquals(0, session.bulletSafeFallBonus(1));
        session.accept(new MovementInput(1, false, false, 0, 0), true, false, true, 2, DEFAULTS);
        var boosted = new MovementValues(a -> a == MovementAttribute.BULLET_JUMP_STRENGTH ? 50 : a.defaultValue());
        var airBullet = new MovementInput(2, true, true, 0, 0);
        assertEquals(JumpKind.BULLET, session.accept(airBullet, true, false, true, 3, boosted).jump());
        assertEquals(7, session.bulletSafeFallBonus(3));
    }

    @Test void followUpJumpAndRepeatedPacketsDoNotRefreshTheWindow() {
        session.accept(launch, true, true, true, 12, DEFAULTS);
        session.observe(true, true, true, 12);
        assertEquals(7, session.bulletSafeFallBonus(12));
        session.accept(new MovementInput(1, false, false, 0, 0), true, false, true, 15, DEFAULTS);
        var followUp = new MovementInput(2, true, true, 0, -90);
        assertEquals(JumpKind.AIR, session.accept(followUp, true, false, true, 16, DEFAULTS).jump());
        assertFalse(session.accept(launch, true, false, true, 75, DEFAULTS).processed());
        session.expire(111);
        assertEquals(7, session.bulletSafeFallBonus(111));
        assertEquals(0, session.bulletSafeFallBonus(112));
    }

    @Test void groundObservationAndInputBeforeLandingSettlementKeepTheBonus() {
        session.accept(launch, true, true, true, 0, DEFAULTS);
        session.observe(true, false, true, 1);
        session.update(true, true, true, 29, DEFAULTS, ParkourFrame.EMPTY);
        session.accept(new MovementInput(1, false, false, 0, 0), true, true, true, 29, DEFAULTS);
        assertFalse(session.bulletJumping());
        assertEquals(7, session.bulletSafeFallBonus(29));
        session.endBulletFallProtection();
        assertEquals(0, session.bulletSafeFallBonus(29));
        session.observe(true, false, true, 30);
        assertEquals(0, session.bulletSafeFallBonus(30));
    }

    @Test void invalidationCancelsAnUnsettledJump() {
        session.accept(launch, true, true, true, 0, DEFAULTS);
        session.observe(false, false, true, 1);
        assertEquals(0, session.bulletSafeFallBonus(1));
    }
}
