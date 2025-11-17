// Generated from /home/user/pompp_tools/src/dsl/pompp_dsl_v2.g4 by ANTLR 4.13.1
package parser;
import org.antlr.v4.runtime.tree.ParseTreeVisitor;

/**
 * This interface defines a complete generic visitor for a parse tree produced
 * by {@link pompp_dsl_v2Parser}.
 *
 * @param <T> The return type of the visit operation. Use {@link Void} for
 * operations with no return type.
 */
public interface pompp_dsl_v2Visitor<T> extends ParseTreeVisitor<T> {
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#program}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitProgram(pompp_dsl_v2Parser.ProgramContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#statement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitStatement(pompp_dsl_v2Parser.StatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#simpleStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSimpleStatement(pompp_dsl_v2Parser.SimpleStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#blockStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitBlockStatement(pompp_dsl_v2Parser.BlockStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#assignStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitAssignStatement(pompp_dsl_v2Parser.AssignStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#printStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPrintStatement(pompp_dsl_v2Parser.PrintStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#createStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCreateStatement(pompp_dsl_v2Parser.CreateStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#deleteStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDeleteStatement(pompp_dsl_v2Parser.DeleteStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#addStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitAddStatement(pompp_dsl_v2Parser.AddStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#removeStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitRemoveStatement(pompp_dsl_v2Parser.RemoveStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#listStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitListStatement(pompp_dsl_v2Parser.ListStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#getStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitGetStatement(pompp_dsl_v2Parser.GetStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetStatement(pompp_dsl_v2Parser.SetStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#switchStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSwitchStatement(pompp_dsl_v2Parser.SwitchStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#submitStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSubmitStatement(pompp_dsl_v2Parser.SubmitStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#insertStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitInsertStatement(pompp_dsl_v2Parser.InsertStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#commentOutStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCommentOutStatement(pompp_dsl_v2Parser.CommentOutStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#modelStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitModelStatement(pompp_dsl_v2Parser.ModelStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#trainStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitTrainStatement(pompp_dsl_v2Parser.TrainStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#predictStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPredictStatement(pompp_dsl_v2Parser.PredictStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#evaluateStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitEvaluateStatement(pompp_dsl_v2Parser.EvaluateStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#saveModelStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSaveModelStatement(pompp_dsl_v2Parser.SaveModelStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#loadModelStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitLoadModelStatement(pompp_dsl_v2Parser.LoadModelStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#compareModelsStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCompareModelsStatement(pompp_dsl_v2Parser.CompareModelsStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#modelType}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitModelType(pompp_dsl_v2Parser.ModelTypeContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#nnArchitecture}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitNnArchitecture(pompp_dsl_v2Parser.NnArchitectureContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#featureList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitFeatureList(pompp_dsl_v2Parser.FeatureListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#metricList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitMetricList(pompp_dsl_v2Parser.MetricListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#objectList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitObjectList(pompp_dsl_v2Parser.ObjectListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#compareMetric}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCompareMetric(pompp_dsl_v2Parser.CompareMetricContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#modelOptions}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitModelOptions(pompp_dsl_v2Parser.ModelOptionsContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#modelOption}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitModelOption(pompp_dsl_v2Parser.ModelOptionContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#powerKnobStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPowerKnobStatement(pompp_dsl_v2Parser.PowerKnobStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setFreqStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetFreqStatement(pompp_dsl_v2Parser.SetFreqStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setPowerCapStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetPowerCapStatement(pompp_dsl_v2Parser.SetPowerCapStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setGovernorStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetGovernorStatement(pompp_dsl_v2Parser.SetGovernorStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setCoreStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetCoreStatement(pompp_dsl_v2Parser.SetCoreStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#setAffinityStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSetAffinityStatement(pompp_dsl_v2Parser.SetAffinityStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#nodeSpec}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitNodeSpec(pompp_dsl_v2Parser.NodeSpecContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#powerDomain}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPowerDomain(pompp_dsl_v2Parser.PowerDomainContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#governor}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitGovernor(pompp_dsl_v2Parser.GovernorContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#coreAction}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCoreAction(pompp_dsl_v2Parser.CoreActionContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#processSpec}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitProcessSpec(pompp_dsl_v2Parser.ProcessSpecContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#coreSpec}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCoreSpec(pompp_dsl_v2Parser.CoreSpecContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#visualizationStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitVisualizationStatement(pompp_dsl_v2Parser.VisualizationStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#plotStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPlotStatement(pompp_dsl_v2Parser.PlotStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#chartStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitChartStatement(pompp_dsl_v2Parser.ChartStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#dashboardStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDashboardStatement(pompp_dsl_v2Parser.DashboardStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#exportStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitExportStatement(pompp_dsl_v2Parser.ExportStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#plotType}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPlotType(pompp_dsl_v2Parser.PlotTypeContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#chartType}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitChartType(pompp_dsl_v2Parser.ChartTypeContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#dataSource}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDataSource(pompp_dsl_v2Parser.DataSourceContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#labelList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitLabelList(pompp_dsl_v2Parser.LabelListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#widgetList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitWidgetList(pompp_dsl_v2Parser.WidgetListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#widget}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitWidget(pompp_dsl_v2Parser.WidgetContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#layoutSpec}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitLayoutSpec(pompp_dsl_v2Parser.LayoutSpecContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#exportFormat}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitExportFormat(pompp_dsl_v2Parser.ExportFormatContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#dataStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDataStatement(pompp_dsl_v2Parser.DataStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#sampleStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitSampleStatement(pompp_dsl_v2Parser.SampleStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#collectStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCollectStatement(pompp_dsl_v2Parser.CollectStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#aggregateStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitAggregateStatement(pompp_dsl_v2Parser.AggregateStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#metricType}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitMetricType(pompp_dsl_v2Parser.MetricTypeContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#aggregateFunc}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitAggregateFunc(pompp_dsl_v2Parser.AggregateFuncContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#monitorStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitMonitorStatement(pompp_dsl_v2Parser.MonitorStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#conditionalStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitConditionalStatement(pompp_dsl_v2Parser.ConditionalStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#loopStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitLoopStatement(pompp_dsl_v2Parser.LoopStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#loopRange}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitLoopRange(pompp_dsl_v2Parser.LoopRangeContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#functionStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitFunctionStatement(pompp_dsl_v2Parser.FunctionStatementContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#parameterList}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitParameterList(pompp_dsl_v2Parser.ParameterListContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#expression}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitExpression(pompp_dsl_v2Parser.ExpressionContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#primary}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitPrimary(pompp_dsl_v2Parser.PrimaryContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#functionCall}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitFunctionCall(pompp_dsl_v2Parser.FunctionCallContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#arrayLiteral}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitArrayLiteral(pompp_dsl_v2Parser.ArrayLiteralContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#dictLiteral}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDictLiteral(pompp_dsl_v2Parser.DictLiteralContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#dictEntry}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitDictEntry(pompp_dsl_v2Parser.DictEntryContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#object}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitObject(pompp_dsl_v2Parser.ObjectContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#arrayAccessor}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitArrayAccessor(pompp_dsl_v2Parser.ArrayAccessorContext ctx);
	/**
	 * Visit a parse tree produced by {@link pompp_dsl_v2Parser#commentStatement}.
	 * @param ctx the parse tree
	 * @return the visitor result
	 */
	T visitCommentStatement(pompp_dsl_v2Parser.CommentStatementContext ctx);
}