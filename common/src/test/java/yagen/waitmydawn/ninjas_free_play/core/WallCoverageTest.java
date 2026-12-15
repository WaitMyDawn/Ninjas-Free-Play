package yagen.waitmydawn.ninjas_free_play.core;

import org.junit.jupiter.api.Test;
import yagen.waitmydawn.ninjas_free_play.core.WallCoverage.Rectangle;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WallCoverageTest {
    @Test void rejectsOneBlockRegardlessOfElevationOrSubdivision() {
        assertFalse(WallCoverage.supportsDash(List.of(new Rectangle(-1, 1, -5, 1)), 0, 0, .81));
        assertFalse(WallCoverage.supportsDash(List.of(new Rectangle(-1, 1, .5, 1.5)), 0, 0, .81));
        assertFalse(WallCoverage.supportsDash(List.of(new Rectangle(-1, 1, -8, -7.5),
                new Rectangle(-1, 1, -7.5, -7)), 0, -8, -7.19));
    }

    @Test void joinsOnlyConnectedFacesOnThePlayersVerticalLine() {
        var step = new Rectangle(-1, 1, 0, 1);
        assertFalse(WallCoverage.supportsDash(List.of(step, new Rectangle(-1, 1, 1.01, 3)), 0, 0, .81));
        assertFalse(WallCoverage.supportsDash(List.of(step, new Rectangle(.1, 1, 1, 3)), 0, 0, .81));
        assertTrue(WallCoverage.supportsDash(List.of(new Rectangle(-1, 1, 1, 1.5), step), 0, .1, .91));
        assertFalse(WallCoverage.supportsDash(List.of(new Rectangle(-1, 1, 1, 1.5), step), 0, .5, 1.31));
    }
}
