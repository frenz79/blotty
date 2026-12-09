package com.blotty.core.functions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.blotty.core.types.IGenericField;

public class FunctionsRegistry {

	private final Map<String,FunctionHandler> functions = new ConcurrentHashMap<>();
	
	public boolean hasFunctions() {
		return !functions.isEmpty();
	}
	
	public void registerFunc(String name, ComputeFunc<IGenericField<?>> f ) {
		this.functions.put(name, new FunctionHandler(name, f));
	}
	
	public FunctionHandler getFunc(String name) {
		return this.functions.get(name);
	}
}
