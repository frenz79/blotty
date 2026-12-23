/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.functions;

public class FunctionExecMetrics {
	
	private long lastExecTime;
	private long execCounter;
	private long lastExecDurationNanos;
	private long maxExecDurationNanos = Long.MIN_VALUE;
	private long sumExecDurationNanos = 0L;
	
	public FunctionExecMetrics execDone(long durationNanos) {
		this.lastExecTime = System.currentTimeMillis();
		this.execCounter++;
		this.lastExecDurationNanos = durationNanos;
		if (durationNanos>maxExecDurationNanos) {
			maxExecDurationNanos = durationNanos;
		}
		sumExecDurationNanos += durationNanos;
		return this;
	}
	
	public long getLastExecTime() {
		return lastExecTime;
	}

	public long getExecCounter() {
		return execCounter;
	}

	public long getLastExecDurationNanos() {
		return lastExecDurationNanos;
	}
	
	public long getMaxExecDurationNanos() {
		return maxExecDurationNanos;
	}

	public long getAvgExecDurationNanos() {
		return sumExecDurationNanos / execCounter;
	}

	@Override
	public String toString() {
		return "FunctionExecMetrics [lastExecTime=" + lastExecTime + ", execCounter=" + execCounter
				+ ", lastExecDurationNanos=" + lastExecDurationNanos + ", maxExecDurationNanos=" + maxExecDurationNanos
				+ ", sumExecDurationNanos=" + sumExecDurationNanos + "]";
	}
	
}
