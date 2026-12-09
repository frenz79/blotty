package com.blotty.core.functions;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.blotty.core.AbstractRowsModel;
import com.blotty.core.functions.FunctionHandler.ComputeStrategy;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.types.IGenericField;

public class FunctionsRegistry {

	private final Map<String,FunctionHandler> functions = new ConcurrentHashMap<>();
	private final List<FunctionHandler> periodicFunctions = new CopyOnWriteArrayList<>();
	private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
	private final AbstractRowsModel rowsModel;
	
	public FunctionsRegistry(AbstractRowsModel rowsModel) {
		super();
		this.rowsModel = rowsModel;
	}
	
	public boolean hasFunctions() {
		return !functions.isEmpty();
	}
	
	public void registerFunc(FunctionHandler fa ) {
		this.functions.put(fa.getFuncId(), fa);
		if (fa.getComputeStrategy()==ComputeStrategy.PERIODIC) {
			this.periodicFunctions.add(fa);
			scheduler.scheduleAtFixedRate(() -> {
				IGenericField<?>[] rowValues = getRowValues(fa.getRowKey());
				fa.compute(rowValues, RowChange.allChanged(0));				
			}, 0, fa.getDuration().getSeconds(), TimeUnit.SECONDS);
		}
	}
	
	private IGenericField<?>[] getRowValues(IGenericField<?> rowKey) {
		return rowsModel.getRow(rowKey).getFields();
	}

	public FunctionHandler getFunc(String name) {
		return this.functions.get(name);
	}
}
