package com.baoqi.report.core.formula;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormulaEngineTest {

    private final FormulaEngine engine = new FormulaEngine();

    @Test
    void testBasicAndExcelFunctions() {
        Object[][] grid = {
                {"华东", "手机", 100},
                {"华东", "电脑", 200},
                {"华南", "手机", 150},
                {"华北", "平板", 80}
        };
        FormulaEngine.CellValueResolver resolver = (r, c) -> {
            if (r >= 0 && r < grid.length && c >= 0 && c < grid[r].length) {
                return grid[r][c];
            }
            return null;
        };

        assertEquals(530L, engine.evaluate("=SUM(C1:C4)", resolver));
        assertEquals(132.5, engine.evaluate("=AVERAGE(C1:C4)", resolver));
        assertEquals(300L, engine.evaluate("=SUMIFS(C1:C4, A1:A4, \"华东\")", resolver));
        assertEquals(100L, engine.evaluate("=SUMIFS(C1:C4, A1:A4, \"华东\", B1:B4, \"手机\")", resolver));
        assertEquals("电脑", engine.evaluate("=IF(C2>150, B2, \"其他\")", resolver));
        assertEquals(150, engine.evaluate("=VLOOKUP(\"华南\", A1:C4, 3, FALSE)", resolver));
    }
}
