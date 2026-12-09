package com.blotty.core.functions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.blotty.core.AbstractRowsModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.functions.FunctionHandler.ComputeResult;
import com.blotty.core.functions.FunctionHandler.ComputeStrategy;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.types.IGenericField;

public class FunctionsRegistry {

	private final Map<String,FunctionHandler> functions = new HashMap<>();
	private final List<FunctionHandler> periodicFunctions = new ArrayList<>();
	private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
	private final AbstractRowsModel rowsModel;
	private boolean initialized = false;
	
	public FunctionsRegistry(AbstractRowsModel rowsModel) {
		super();
		this.rowsModel = rowsModel;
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
	
	public synchronized void registerFunc(FunctionHandler fa ) {
		if (initialized) {
			throw new IllegalArgumentException("Cannot register a functions when registry has already been initialized");
		}
		this.functions.put(fa.getFuncId(), fa);
		if (fa.getComputeStrategy()==ComputeStrategy.PERIODIC) {
			this.periodicFunctions.add(fa);
			scheduler.scheduleAtFixedRate(() -> {
				Row row = rowsModel.getRow(fa.getRowKey());
				ComputeResult ret = fa.internalCompute(row.getFields(), RowChange.allChanged(0));
				if (ret.result()) {
					// TODO
					// row.updateWith( ret.value() );
				}
			}, 0, fa.getDuration().getSeconds(), TimeUnit.SECONDS);
		}
	}
	
	public FunctionHandler getFunc(String name) {
		return this.functions.get(name);
	}
}
