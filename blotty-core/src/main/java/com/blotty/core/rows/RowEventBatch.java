/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.rows;

import java.util.ArrayList;
import java.util.List;

public class RowEventBatch extends AbstractRowEvent {

	private List<RowEvent> rowEvents = new ArrayList<>();
	
	public RowEventBatch(RowAction action) {
		super(action);
	}

	public List<RowEvent> getRowEvents() {
		return rowEvents;
	}

	public void setRowEvents(List<RowEvent> rowEvents) {
		this.rowEvents = rowEvents;
	}

	public RowEventBatch addEvent(RowEvent e) {
		rowEvents.add(e);
		return this;
	}

	@Override
	public String toString() {
		return "RowEventBatch [rowEvents=" + rowEvents + "]";
	}
}
