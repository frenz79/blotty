package com.blotty.core.functions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.blotty.core.AbstractRowsModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.CircularRingBuffer;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.functions.FunctionHandler.ComputeResult;
import com.blotty.core.functions.FunctionHandler.ComputeStrategy;

public class FunctionsRegistry {

	private final Map<String,FunctionHandler> functions = new HashMap<>();
	private final List<FunctionHandler> periodicFunctions = new ArrayList<>();
	private final ScheduledExecutorService scheduler;
	private final AbstractRowsModel rowsModel;
	private boolean initialized = false;
	private final CircularRingBuffer<ComputeResult> computeErrorsQueue;
	
	public FunctionsRegistry(ScheduledExecutorService scheduler, AbstractRowsModel rowsModel) {
		super();
		this.rowsModel = rowsModel;
		this.scheduler = scheduler;
		// TODO: make it parametric
		this.computeErrorsQueue = new CircularRingBuffer<>(1024);
	}
	
	public synchronized FunctionsRegistry initialize(ColumnsModel colsModel) throws ColumnsModelException {
		if (initialized) {
			throw new IllegalArgumentException("Function already initialized");
		}
		
		for (Column col : colsModel.getComputedColumns()) {
			FunctionHandler fa = col.getComputeFunction();
			functions.put(fa.getFuncId(), fa);
		}
		
		for (FunctionHandler fa : functions.values()) {
			fa.initialize(colsModel);
		}
		this.initialized = true;
		return this;
	}
	
	public boolean hasFunctions() {
		return !functions.isEmpty();
	}
	
	public synchronized void registerFunc(FunctionHandler fa) {
		if (initialized) {
			throw new IllegalArgumentException("Cannot register a function when registry has not been initialized");
		}
		if (this.functions.containsKey(fa.getFuncId())) {
			throw new IllegalArgumentException("Function named:%s has already been registered, names must be unique.".formatted(fa.getFuncId()));
		}
		if (fa.getTargetColumn()==null) {
			throw new IllegalArgumentException("Function named:%s has no target column assigned".formatted(fa.getFuncId()));
		}
		
		this.functions.put(fa.getFuncId(), fa);
		if (fa.getComputeStrategy()==ComputeStrategy.PERIODIC) {
			this.periodicFunctions.add(fa);
			scheduler.scheduleAtFixedRate(() -> {	
				try {
					rowsModel.stream( row -> {
						// Row has mutable fields that are changed directly from compute() func
						// Errors are traced into registry
						fa.internalCompute(row.getFields());
						return true;
					});
				} catch (RowsModelException e) {
					e.printStackTrace();
				} catch (FilterExpressionException e) {
					e.printStackTrace();
				}								
			}, 0, fa.getDuration().getSeconds(), TimeUnit.SECONDS);
		}
		
		fa.setRegistry(this);
	}
	
	void traceError(ComputeResult ret) {
		computeErrorsQueue.add(ret);
	}

	public FunctionHandler getFunc(String name) {
		return this.functions.get(name);
	}
}
