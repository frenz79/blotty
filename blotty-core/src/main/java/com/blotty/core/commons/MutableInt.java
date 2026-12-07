package com.blotty.core.commons;

public class MutableInt {
	public int value = 0;
	
	public int inc() {
		return ++value;
	}
}