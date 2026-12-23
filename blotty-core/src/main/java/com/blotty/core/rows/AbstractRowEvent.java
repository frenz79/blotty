/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.rows;

public abstract class AbstractRowEvent {

	public static enum RowAction {
		ADD,
		UPD,
		DEL		
	}

	private final RowAction action;
	private final long eventTime = System.currentTimeMillis();
	
	public AbstractRowEvent(RowAction action) {
		super();
		this.action = action;
	}

	public RowAction getAction() {
		return action;
	}

	public long getEventTime() {
		return eventTime;
	}

	@Override
	public String toString() {
		return "AbstractRowEvent [action=" + action + ", eventTime=" + eventTime + "]";
	}
}
