package visitor;

/**
 * Unit tests for DSLVisitor
 *
 * Tests ELSE IF implementation, expression evaluation, and visitor pattern.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import interpreter.*;
import bridge.PythonBridge;
import parser.*;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

import java.io.*;

public class DSLVisitorTest {

    private Interpreter interpreter;
    private PythonBridge pythonBridge;
    private DSLVisitor visitor;

    @Before
    public void setUp() {
        interpreter = new Interpreter();
        pythonBridge = new PythonBridge("/tmp/scripts");
        visitor = new DSLVisitor(interpreter, pythonBridge);
    }

    private pompp_dsl_v2Parser parseProgram(String code) {
        CharStream input = CharStreams.fromString(code);
        pompp_dsl_v2Lexer lexer = new pompp_dsl_v2Lexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        return new pompp_dsl_v2Parser(tokens);
    }

    @Test
    public void testSimpleAssignment() {
        String code = "SET $x = 42;";
        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(42, interpreter.getVariables().getValue("x"));
    }

    @Test
    public void testPrintStatement() {
        String code = "PRINT \"Hello World\";";
        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        ByteArrayOutputStream outContent = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outContent));

        visitor.visit(tree);

        System.setOut(originalOut);
        assertEquals("Hello World", outContent.toString());
    }

    @Test
    public void testIfStatement() {
        String code =
            "SET $x = 10;\n" +
            "IF $x > 5 THEN\n" +
            "  SET $result = 1;\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(1, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testIfElseStatement() {
        String code =
            "SET $x = 3;\n" +
            "IF $x > 5 THEN\n" +
            "  SET $result = 1;\n" +
            "ELSE\n" +
            "  SET $result = 0;\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(0, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testElseIfStatement() {
        String code =
            "SET $x = 7;\n" +
            "IF $x < 5 THEN\n" +
            "  SET $result = 1;\n" +
            "ELSE IF $x < 10 THEN\n" +
            "  SET $result = 2;\n" +
            "ELSE\n" +
            "  SET $result = 3;\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(2, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testMultipleElseIfStatement() {
        String code =
            "SET $x = 15;\n" +
            "IF $x < 5 THEN\n" +
            "  SET $result = 1;\n" +
            "ELSE IF $x < 10 THEN\n" +
            "  SET $result = 2;\n" +
            "ELSE IF $x < 20 THEN\n" +
            "  SET $result = 3;\n" +
            "ELSE\n" +
            "  SET $result = 4;\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(3, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testLoopStatement() {
        String code =
            "SET $sum = 0;\n" +
            "LOOP $i IN 1 -> 5\n" +
            "  SET $sum = $sum + $i;\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(15, interpreter.getVariables().getValue("sum"));
    }

    @Test
    public void testCreateAndSetStatement() {
        String code =
            "CREATE JOB myjob;\n" +
            "SET myjob NUM_NODES 4;\n" +
            "SET myjob WALLTIME \"01:00:00\";";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertTrue(interpreter.getObjects().containsKey("myjob"));
        assertEquals(4, interpreter.executeGet("myjob", "NUM_NODES"));
        assertEquals("01:00:00", interpreter.executeGet("myjob", "WALLTIME"));
    }

    @Test
    public void testArithmeticExpressions() {
        String code =
            "SET $a = 10;\n" +
            "SET $b = 5;\n" +
            "SET $sum = $a + $b;\n" +
            "SET $diff = $a - $b;\n" +
            "SET $prod = $a * $b;\n" +
            "SET $quot = $a / $b;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(15.0, interpreter.getVariables().getValue("sum"));
        assertEquals(5.0, interpreter.getVariables().getValue("diff"));
        assertEquals(50.0, interpreter.getVariables().getValue("prod"));
        assertEquals(2.0, interpreter.getVariables().getValue("quot"));
    }

    @Test
    public void testStringConcatenation() {
        String code =
            "SET $first = \"Hello\";\n" +
            "SET $second = \" World\";\n" +
            "SET $result = $first + $second;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals("Hello World", interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testComparisonOperators() {
        String code =
            "SET $a = 10;\n" +
            "SET $b = 5;\n" +
            "SET $gt = $a > $b;\n" +
            "SET $lt = $a < $b;\n" +
            "SET $eq = $a == $a;\n" +
            "SET $ne = $a != $b;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(true, interpreter.getVariables().getValue("gt"));
        assertEquals(false, interpreter.getVariables().getValue("lt"));
        assertEquals(true, interpreter.getVariables().getValue("eq"));
        assertEquals(true, interpreter.getVariables().getValue("ne"));
    }

    @Test
    public void testLogicalOperators() {
        String code =
            "SET $t = true;\n" +
            "SET $f = false;\n" +
            "SET $and = $t && $t;\n" +
            "SET $or = $t || $f;\n" +
            "SET $not = !$f;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(true, interpreter.getVariables().getValue("and"));
        assertEquals(true, interpreter.getVariables().getValue("or"));
        assertEquals(true, interpreter.getVariables().getValue("not"));
    }

    @Test
    public void testArrayLiterals() {
        String code = "SET $arr = [1, 2, 3, 4, 5];";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        @SuppressWarnings("unchecked")
        java.util.List<Object> arr = (java.util.List<Object>) interpreter.getVariables().getValue("arr");
        assertEquals(5, arr.size());
        assertEquals(1, arr.get(0));
        assertEquals(5, arr.get(4));
    }

    @Test
    public void testNestedIfStatements() {
        String code =
            "SET $x = 10;\n" +
            "IF $x > 5 THEN\n" +
            "  IF $x > 8 THEN\n" +
            "    SET $result = \"large\";\n" +
            "  ELSE\n" +
            "    SET $result = \"medium\";\n" +
            "  END;\n" +
            "ELSE\n" +
            "  SET $result = \"small\";\n" +
            "END;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals("large", interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testComplexProgram() {
        String code =
            "SET $total = 0;\n" +
            "SET $count = 10;\n" +
            "LOOP $i IN 1 -> $count\n" +
            "  IF $i % 2 == 0 THEN\n" +
            "    SET $total = $total + $i;\n" +
            "  END;\n" +
            "END;\n" +
            "SET $average = $total / 5;";

        pompp_dsl_v2Parser parser = parseProgram(code);
        pompp_dsl_v2Parser.ProgramContext tree = parser.program();

        visitor.visit(tree);

        assertEquals(30.0, interpreter.getVariables().getValue("total")); // 2+4+6+8+10
        assertEquals(6.0, interpreter.getVariables().getValue("average"));
    }
}
