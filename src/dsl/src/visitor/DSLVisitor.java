package visitor;

/**
 * DSL Visitor for PomPP DSL v2.0
 *
 * Walks the ANTLR parse tree and executes statements via the Interpreter.
 *
 * MAJOR FIX for MAJOR-3: Thread Safety Documentation
 *
 * THREAD SAFETY WARNING:
 * This class is NOT thread-safe and should NOT be shared between threads.
 * Each thread must create its own DSLVisitor instance with its own Interpreter.
 *
 * Reasons for non-thread-safety:
 * 1. Maintains mutable state (interpreter, evaluator, pythonBridge)
 * 2. Visitor pattern inherently maintains traversal state
 * 3. Underlying Interpreter has per-thread variable scopes
 *
 * Usage pattern:
 * - Single-threaded: Reuse one DSLVisitor instance for all scripts
 * - Multi-threaded: Create one DSLVisitor per thread
 *
 * Example (multi-threaded):
 * <pre>
 * ExecutorService executor = Executors.newFixedThreadPool(4);
 * for (Script script : scripts) {
 *     executor.submit(() -> {
 *         // Each thread creates its own visitor
 *         Interpreter interp = new Interpreter();
 *         PythonBridge bridge = new PythonBridge(scriptsPath);
 *         DSLVisitor visitor = new DSLVisitor(interp, bridge);
 *         visitor.visit(script.parseTree);
 *     });
 * }
 * </pre>
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import parser.*;
import interpreter.*;
import bridge.PythonBridge;

import org.antlr.v4.runtime.tree.AbstractParseTreeVisitor;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.*;

/**
 * IMPORTANT: This class is NOT thread-safe. Do not share instances between threads.
 */
public class DSLVisitor extends pompp_dsl_v2BaseVisitor<Object> {

    private Interpreter interpreter;
    private ExpressionEvaluator evaluator;
    private PythonBridge pythonBridge;

    /**
     * Create a new DSLVisitor.
     *
     * THREAD SAFETY: Each thread must create its own DSLVisitor instance.
     *
     * @param interpreter Interpreter instance (not shared between threads)
     * @param pythonBridge PythonBridge instance (can be shared if thread-safe)
     */
    public DSLVisitor(Interpreter interpreter, PythonBridge pythonBridge) {
        this.interpreter = interpreter;
        this.evaluator = interpreter.getEvaluator();
        this.pythonBridge = pythonBridge;
    }

    @Override
    public Object visitProgram(pompp_dsl_v2Parser.ProgramContext ctx) {
        // logger.info("Executing DSL program with {} statements", ctx.statement().size());
        for (pompp_dsl_v2Parser.StatementContext stmt : ctx.statement()) {
            visit(stmt);
        }
        return null;
    }

    @Override
    public Object visitAssignStatement(pompp_dsl_v2Parser.AssignStatementContext ctx) {
        String varName = ctx.Variable().getText();
        Object value = visit(ctx.expression());
        interpreter.executeAssignment(varName, value);
        return null;
    }

    @Override
    public Object visitPrintStatement(pompp_dsl_v2Parser.PrintStatementContext ctx) {
        Object value = visit(ctx.expression());
        interpreter.executePrint(value);
        return null;
    }

    @Override
    public Object visitCreateStatement(pompp_dsl_v2Parser.CreateStatementContext ctx) {
        String type = ctx.Type().getText();
        String objectName = ctx.object().getText();
        interpreter.executeCreate(type, objectName);
        return null;
    }

    @Override
    public Object visitSetStatement(pompp_dsl_v2Parser.SetStatementContext ctx) {
        String objectName = ctx.object().getText();
        String property = ctx.Property().getText();
        Object value = visit(ctx.expression());
        interpreter.executeSet(objectName, property, value);
        return null;
    }

    @Override
    public Object visitGetStatement(pompp_dsl_v2Parser.GetStatementContext ctx) {
        String objectName = ctx.object().getText();
        String property = ctx.Property() != null ? ctx.Property().getText() : "ALL";
        return interpreter.executeGet(objectName, property);
    }

    @Override
    public Object visitListStatement(pompp_dsl_v2Parser.ListStatementContext ctx) {
        String type = ctx.Type() != null ? ctx.Type().getText() : "ALL";
        interpreter.executeList(type);
        return null;
    }

    @Override
    public Object visitDeleteStatement(pompp_dsl_v2Parser.DeleteStatementContext ctx) {
        String objectName = ctx.object().getText();
        interpreter.executeDelete(objectName);
        return null;
    }

    @Override
    public Object visitSubmitStatement(pompp_dsl_v2Parser.SubmitStatementContext ctx) {
        String objectName = ctx.object().getText();
        interpreter.executeSubmit(objectName);
        return null;
    }

    /**
     * Represents a conditional block (IF, ELSE IF, or ELSE)
     */
    private static class ConditionalBlock {
        Object condition; // null for ELSE block
        List<pompp_dsl_v2Parser.StatementContext> statements;

        ConditionalBlock(Object condition) {
            this.condition = condition;
            this.statements = new ArrayList<>();
        }
    }

    @Override
    public Object visitConditionalStatement(pompp_dsl_v2Parser.ConditionalStatementContext ctx) {
        // Parse all conditional blocks (IF, ELSE IF, ELSE)
        List<ConditionalBlock> blocks = new ArrayList<>();
        ConditionalBlock currentBlock = null;
        int expressionIndex = 0;

        for (int i = 0; i < ctx.getChildCount(); i++) {
            ParseTree child = ctx.getChild(i);
            String text = child.getText();

            if (text.equals("IF")) {
                // Start new IF or ELSE IF block
                if (expressionIndex < ctx.expression().size()) {
                    Object condition = visit(ctx.expression(expressionIndex));
                    currentBlock = new ConditionalBlock(condition);
                    blocks.add(currentBlock);
                    expressionIndex++;
                }
            } else if (text.equals("THEN")) {
                // Continue - THEN just marks the start of the block body
                continue;
            } else if (text.equals("ELSE")) {
                // Check if this is ELSE IF or final ELSE
                if (i + 1 < ctx.getChildCount() && ctx.getChild(i + 1).getText().equals("IF")) {
                    // ELSE IF - the IF will be handled in next iteration
                    currentBlock = null;
                } else {
                    // Final ELSE block with no condition
                    currentBlock = new ConditionalBlock(null);
                    blocks.add(currentBlock);
                }
            } else if (text.equals("END")) {
                // End of conditional statement
                currentBlock = null;
            } else if (child instanceof pompp_dsl_v2Parser.StatementContext) {
                // Add statement to current block
                if (currentBlock != null) {
                    currentBlock.statements.add((pompp_dsl_v2Parser.StatementContext) child);
                }
            }
        }

        // Execute the first block whose condition is true
        for (ConditionalBlock block : blocks) {
            if (block.condition == null) {
                // ELSE block - always execute if reached
                for (pompp_dsl_v2Parser.StatementContext stmt : block.statements) {
                    visit(stmt);
                }
                break;
            } else {
                // IF or ELSE IF block - check condition
                boolean condition = toBoolean(block.condition);
                if (condition) {
                    for (pompp_dsl_v2Parser.StatementContext stmt : block.statements) {
                        visit(stmt);
                    }
                    break; // Don't evaluate remaining blocks
                }
            }
        }

        return null;
    }

    @Override
    public Object visitLoopStatement(pompp_dsl_v2Parser.LoopStatementContext ctx) {
        String varName = ctx.Variable().getText();
        pompp_dsl_v2Parser.LoopRangeContext rangeCtx = ctx.loopRange();

        if (rangeCtx.expression().size() == 2) {
            // Range loop: IN start -> end
            int start = toInt(visit(rangeCtx.expression(0)));
            int end = toInt(visit(rangeCtx.expression(1)));

            for (int i = start; i <= end; i++) {
                interpreter.getVariables().setVariable(varName, i);

                // Execute loop body
                for (pompp_dsl_v2Parser.StatementContext stmt : ctx.statement()) {
                    visit(stmt);
                }
            }
        } else {
            // Count loop: IN count
            int count = toInt(visit(rangeCtx.expression(0)));

            for (int i = 0; i < count; i++) {
                interpreter.getVariables().setVariable(varName, i);

                // Execute loop body
                for (pompp_dsl_v2Parser.StatementContext stmt : ctx.statement()) {
                    visit(stmt);
                }
            }
        }

        return null;
    }

    @Override
    public Object visitTrainStatement(pompp_dsl_v2Parser.TrainStatementContext ctx) {
        String modelName = ctx.object().getText();
        String modelType = extractModelType(ctx.modelType());
        Object dataSource = visit(ctx.expression(0));
        Object target = ctx.expression().size() > 1 ? visit(ctx.expression(1)) : null;
        Map<String, Object> options = new HashMap<>();

        pythonBridge.trainModel(modelName, modelType, dataSource, target, options);
        return null;
    }

    @Override
    public Object visitPredictStatement(pompp_dsl_v2Parser.PredictStatementContext ctx) {
        String resultVar = ctx.Variable().getText();
        String modelName = ctx.object().getText();
        Object features = visit(ctx.expression());

        double result = pythonBridge.predict(modelName, features);
        interpreter.getVariables().setVariable(resultVar, result);
        return null;
    }

    @Override
    public Object visitSetFreqStatement(pompp_dsl_v2Parser.SetFreqStatementContext ctx) {
        String nodeSpec = ctx.nodeSpec() != null ? ctx.nodeSpec().getText() : "ALL_NODES";
        double freq = toDouble(visit(ctx.expression()));
        String fullText = ctx.getText();
        String unit = fullText.contains("MHZ") ? "MHZ" : "GHZ";

        pythonBridge.setFrequency(nodeSpec, freq, unit);
        return null;
    }

    @Override
    public Object visitSetPowerCapStatement(pompp_dsl_v2Parser.SetPowerCapStatementContext ctx) {
        String nodeSpec = ctx.nodeSpec() != null ? ctx.nodeSpec().getText() : "ALL_NODES";
        String domain = ctx.powerDomain().getText();
        double power = toDouble(visit(ctx.expression()));
        String fullText = ctx.getText();
        String unit = fullText.contains("WATTS") ? "WATTS" : "W";

        pythonBridge.setPowerCap(nodeSpec, domain, power, unit);
        return null;
    }

    @Override
    public Object visitSetGovernorStatement(pompp_dsl_v2Parser.SetGovernorStatementContext ctx) {
        String nodeSpec = ctx.nodeSpec() != null ? ctx.nodeSpec().getText() : "ALL_NODES";
        String governor = ctx.governor().getText();

        interpreter.executeSetGovernor(nodeSpec, governor);
        return null;
    }

    @Override
    public Object visitPlotStatement(pompp_dsl_v2Parser.PlotStatementContext ctx) {
        String plotType = ctx.plotType().getText();
        Object xData = visit(ctx.expression(0));
        Object yData = ctx.expression().size() > 1 ? visit(ctx.expression(1)) : null;
        String title = extractStringLiteral(ctx, "TITLE");
        String savePath = extractStringLiteral(ctx, "SAVE");

        pythonBridge.createPlot(plotType, xData, yData, title, savePath);
        return null;
    }

    @Override
    public Object visitSampleStatement(pompp_dsl_v2Parser.SampleStatementContext ctx) {
        String metricType = ctx.metricType().getText();
        String nodeSpec = ctx.nodeSpec() != null ? ctx.nodeSpec().getText() : "ALL_NODES";
        double interval = ctx.expression().size() > 0 ? toDouble(visit(ctx.expression(0))) : 1.0;
        double duration = ctx.expression().size() > 1 ? toDouble(visit(ctx.expression(1))) : 60.0;
        String resultVar = ctx.Variable() != null ? ctx.Variable().getText() : null;

        List<Double> data = pythonBridge.sampleMetrics(metricType, nodeSpec, interval, duration);

        if (resultVar != null) {
            interpreter.getVariables().setVariable(resultVar, data);
        }

        return null;
    }

    @Override
    public Object visitAggregateStatement(pompp_dsl_v2Parser.AggregateStatementContext ctx) {
        String dataVar = ctx.Variable(0).getText();
        String function = ctx.aggregateFunc().getText().split("\\s+")[0];
        String resultVar = ctx.Variable().size() > 1 ? ctx.Variable(1).getText() : null;

        interpreter.executeAggregate(dataVar, function, resultVar);
        return null;
    }

    // Expression visitors

    @Override
    public Object visitExpression(pompp_dsl_v2Parser.ExpressionContext ctx) {
        // Handle different expression types
        if (ctx.primary() != null) {
            return visit(ctx.primary());
        }

        // Array literal
        if (ctx.arrayLiteral() != null) {
            return visitArrayLiteral(ctx.arrayLiteral());
        }

        // Dictionary literal
        if (ctx.dictLiteral() != null) {
            return visitDictLiteral(ctx.dictLiteral());
        }

        // Function call
        if (ctx.functionCall() != null) {
            return visit(ctx.functionCall());
        }

        // Binary operators
        if (ctx.expression().size() == 2) {
            Object left = visit(ctx.expression(0));
            Object right = visit(ctx.expression(1));
            String op = ctx.op != null ? ctx.op.getText() : null;

            if (op != null) {
                // Arithmetic
                if (op.matches("[+\\-*/%]")) {
                    return evaluator.evaluateArithmetic(left, op, right);
                }
                // Relational
                else if (op.matches("==|!=|<|>|<=|>=")) {
                    return evaluator.evaluateRelational(left, op, right);
                }
                // Logical
                else if (op.matches("&&|\\|\\|")) {
                    return evaluator.evaluateLogical(left, op, right);
                }
            }
        }

        // Unary operators
        if (ctx.getChildCount() == 2 && ctx.expression().size() == 1) {
            String op = ctx.getChild(0).getText();
            Object operand = visit(ctx.expression(0));

            if (op.equals("!")) {
                return evaluator.evaluateNot(operand);
            } else if (op.equals("-")) {
                return evaluator.evaluateUnaryMinus(operand);
            }
        }

        // Parentheses
        if (ctx.getChild(0).getText().equals("(")) {
            return visit(ctx.expression(0));
        }

        return null;
    }

    @Override
    public Object visitPrimary(pompp_dsl_v2Parser.PrimaryContext ctx) {
        if (ctx.Integer() != null) {
            return Integer.parseInt(ctx.Integer().getText());
        }
        if (ctx.Floating() != null) {
            return Double.parseDouble(ctx.Floating().getText());
        }
        if (ctx.StringLiteral() != null) {
            String str = ctx.StringLiteral().getText();
            return str.substring(1, str.length() - 1); // Remove quotes
        }
        if (ctx.Variable() != null) {
            return interpreter.getVariables().getValue(ctx.Variable().getText());
        }
        if (ctx.getText().equals("TRUE")) {
            return true;
        }
        if (ctx.getText().equals("FALSE")) {
            return false;
        }
        if (ctx.getText().equals("NULL") || ctx.getText().equals("NONE")) {
            return null;
        }

        return ctx.getText();
    }

    @Override
    public Object visitArrayLiteral(pompp_dsl_v2Parser.ArrayLiteralContext ctx) {
        List<Object> array = new ArrayList<>();

        if (ctx.expression() != null) {
            for (pompp_dsl_v2Parser.ExpressionContext exprCtx : ctx.expression()) {
                Object value = visit(exprCtx);
                array.add(value);
            }
        }

        return array;
    }

    @Override
    public Object visitDictLiteral(pompp_dsl_v2Parser.DictLiteralContext ctx) {
        Map<String, Object> dict = new HashMap<>();

        if (ctx.dictEntry() != null) {
            for (pompp_dsl_v2Parser.DictEntryContext entryCtx : ctx.dictEntry()) {
                Object key = visit(entryCtx.expression(0));
                Object value = visit(entryCtx.expression(1));
                dict.put(key.toString(), value);
            }
        }

        return dict;
    }

    // Helper methods

    private String extractModelType(pompp_dsl_v2Parser.ModelTypeContext ctx) {
        return ctx.getChild(0).getText();
    }

    private String extractStringLiteral(pompp_dsl_v2Parser.PlotStatementContext ctx, String keyword) {
        for (int i = 0; i < ctx.getChildCount(); i++) {
            if (ctx.getChild(i).getText().equals(keyword) && i + 1 < ctx.getChildCount()) {
                String str = ctx.getChild(i + 1).getText();
                if (str.startsWith("'") || str.startsWith("\"")) {
                    return str.substring(1, str.length() - 1);
                }
                return str;
            }
        }
        return null;
    }

    private boolean toBoolean(Object obj) {
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        }
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue() != 0;
        }
        if (obj == null) {
            return false;
        }
        return true;
    }

    private int toInt(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        throw new RuntimeException("Cannot convert to int: " + obj);
    }

    private double toDouble(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue();
        }
        throw new RuntimeException("Cannot convert to double: " + obj);
    }
}
