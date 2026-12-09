package com.blotty.core.functions;

public class FunctionExecMetrics {
	
	private long lastExecTime;
	private long execCounter;
	private long lastExecDurationNanos;
	private long maxExecDurationNanos;
	private long avgExecDurationNanos;
	
	public long getLastExecTime() {
		return lastExecTime;
	}
	public void setLastExecTime(long lastExecTime) {
		this.lastExecTime = lastExecTime;
	}
	public long getExecCounter() {
		return execCounter;
	}
	public void setExecCounter(long execCounter) {
		this.execCounter = execCounter;
	}
	public long getLastExecDurationNanos() {
		return lastExecDurationNanos;
	}
	public void setLastExecDurationNanos(long lastExecDurationNanos) {
		this.lastExecDurationNanos = lastExecDurationNanos;
	}
	public long getMaxExecDurationNanos() {
		return maxExecDurationNanos;
	}
	public void setMaxExecDurationNanos(long maxExecDurationNanos) {
		this.maxExecDurationNanos = maxExecDurationNanos;
	}
	public long getAvgExecDurationNanos() {
		return avgExecDurationNanos;
	}
	public void setAvgExecDurationNanos(long avgExecDurationNanos) {
		this.avgExecDurationNanos = avgExecDurationNanos;
	}
	@Override
	public String toString() {
		return "FunctionExecMetrics [lastExecTime=" + lastExecTime + ", execCounter=" + execCounter
				+ ", lastExecDurationNanos=" + lastExecDurationNanos + ", maxExecDurationNanos=" + maxExecDurationNanos
				+ ", avgExecDurationNanos=" + avgExecDurationNanos + "]";
	}
	
}
