/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.functions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.CircularRingBuffer;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.functions.FunctionHandler.ComputeResult;
import com.blotty.core.functions.FunctionHandler.ComputeStrategy;

public class FunctionsRegistry {

	private static final long DEFAULT_INITIAL_DELAY_SEC = 1L;
	
	private final Map<String,FunctionHandler> functions = new HashMap<>();
	private final ScheduledExecutorService scheduler;
	private final AbstractDataModel dataModel;
	private boolean initialized = false;
	private final CircularRingBuffer<ComputeResult> computeErrorsQueue;
	
	public FunctionsRegistry(ScheduledExecutorService scheduler, AbstractDataModel dataModel) {
		super();
		this.dataModel = dataModel;
		this.scheduler = scheduler;
		this.computeErrorsQueue = new CircularRingBuffer<>(1024);
	}
	
	public synchronized FunctionsRegistry initialize(ColumnsModel colsModel) throws ColumnsModelException {
		if (initialized) {
			throw new IllegalArgumentException("Function already initialized");
		}
		for (Column col: colsModel.getComputedColumns()) {
			FunctionHandler fa = col.getComputeFunction().initialize(colsModel);
			registerFuncAndStartPeriodic(fa);
		}
		this.initialized = true;
		return this;
	}
	
	private FunctionHandler registerFuncAndStartPeriodic(FunctionHandler fa) {
		if (this.functions.containsKey(fa.getFuncId())) {
			throw new IllegalArgumentException("Function named:%s has already been registered, names must be unique.".formatted(fa.getFuncId()));
		}
		if (fa.getTargetColumn()==null) {
			throw new IllegalArgumentException("Function named:%s has no target column assigned".formatted(fa.getFuncId()));
		}
		
		this.functions.put(fa.getFuncId(), fa);
		fa.setRegistry(this);
		
		if (fa.getComputeStrategy()==ComputeStrategy.PERIODIC) {
			ScheduledFuture<?> fut = scheduler.scheduleAtFixedRate(() -> {	
				try {
					dataModel.stream( row -> {
						// Row has mutable fields that are changed directly from compute() func
						// Errors are traced into registry
						try {
							fa.internalCompute(dataModel, row);
						} catch (RowsTypeException e) {
							traceError(ComputeResult.error(e));
						}
						return true;
					});
				} catch (Exception e) {
					traceError(ComputeResult.error(e));
				} 								
			}, TimeUnit.SECONDS.toNanos(DEFAULT_INITIAL_DELAY_SEC), 
			   fa.getDuration().getNano(), TimeUnit.NANOSECONDS);
			fa.setScheduledFuture(fut);
		}
		return fa;
	}
	
	public boolean hasFunctions() {
		return !functions.isEmpty();
	}
	
	synchronized void traceError(ComputeResult ret) {
		computeErrorsQueue.add(ret);
	}

	public FunctionHandler getFunc(String name) {
		return this.functions.get(name);
	}
	
	public synchronized List<ComputeResult> getLastComputeErrors(){
		return computeErrorsQueue.toList();
	}

	public void close() {
		for ( Entry<String, FunctionHandler> e: functions.entrySet() ) {
			e.getValue().close();
		}
		functions.clear();
		
		computeErrorsQueue.close();
		this.initialized = false;
	}
}
