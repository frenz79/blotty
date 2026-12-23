package com.blotty.core.commons;

public abstract class AsbtractBuilder<B> {

	private boolean used = false;
	
	public abstract B build() throws Exception;
	
	public AsbtractBuilder() {
		if (used) {
			throw new IllegalArgumentException("Builders are not meant to be reused!");
		}
		this.used = true;
	}
}
