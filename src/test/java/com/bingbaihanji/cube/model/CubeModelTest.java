package com.bingbaihanji.cube.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CubeModelTest {

    private CubeModel model;

    @BeforeEach
    void setUp() {
        model = new CubeModel();
    }

    @Test
    void initialState_has27Cubies() {
        assertEquals(27, model.getCubies().size());
    }

    @Test
    void reset_producesSolvedState() {
        model.applyMove(new Move(Face.U, false));
        model.reset();
        Face[][] grid = model.getFaceGrid(Face.U);
        Face color = grid[0][0];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                assertEquals(color, grid[r][c], "All U stickers should be same color after reset");
            }
        }
    }

    @Test
    void applyMove_U_cw_rotatesTopLayer() {
        model.applyMove(new Move(Face.U, false));
        Face[][] uGrid = model.getFaceGrid(Face.U);
        Face color = uGrid[0][0];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                assertEquals(color, uGrid[r][c]);
            }
        }
    }

    @Test
    void applyMove_fourTimes_returnsToSolved() {
        for (int i = 0; i < 4; i++) {
            model.applyMove(new Move(Face.R, false));
        }
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    assertEquals(color, grid[r][c],
                            "Face " + face + " should be uniform after 4x R");
                }
            }
        }
    }

    @Test
    void applyMove_reverse_undoesMove() {
        model.applyMove(new Move(Face.R, false));
        model.applyMove(new Move(Face.R, true));
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    assertEquals(color, grid[r][c],
                            "Face " + face + " should be solved after R + R'");
                }
            }
        }
    }

    @Test
    void applyMove_180_isSelfInverse() {
        model.applyMove(new Move(Face.F, false, 2));
        model.applyMove(new Move(Face.F, false, 2));
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    assertEquals(color, grid[r][c],
                            "Face " + face + " should be solved after F2 + F2");
                }
            }
        }
    }

    @Test
    void scramble_changesState() {
        Face[][] before = model.getFaceGrid(Face.U);
        model.scramble(10);
        Face[][] after = model.getFaceGrid(Face.U);
        boolean changed = false;
        for (int r = 0; r < 3 && !changed; r++) {
            for (int c = 0; c < 3 && !changed; c++) {
                if (before[r][c] != after[r][c]) {
                    changed = true;
                }
            }
        }
        assertTrue(changed, "Scramble should change the cube state");
    }

    @Test
    void getFaceGrid_returnsCorrectColors() {
        Face[][] grid = model.getFaceGrid(Face.U);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                assertEquals(Face.U, grid[r][c], "U face should be all U color");
            }
        }
        grid = model.getFaceGrid(Face.F);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                assertEquals(Face.F, grid[r][c], "F face should be all F color");
            }
        }
    }

    @Test
    void consecutiveMoves_keepEveryOuterSlotCoveredByASticker() {
        model.applyMove(new Move(Face.R, false));
        model.applyMove(new Move(Face.F, false));
        model.applyMove(new Move(Face.U, true));
        model.applyMove(new Move(Face.L, false));
        model.applyMove(new Move(Face.B, true));

        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    assertNotNull(grid[row][col],
                            "Face " + face + " must not expose a cubie's internal side");
                }
            }
        }
    }
}
