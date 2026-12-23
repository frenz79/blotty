/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons;

public class BlottyMath {

	public static float clamp(float v, float min, float max) {
		return v<min
			?min
			:v>max
				?max
				:v;
	}
	
	public static double clamp(double v, double min, double max) {
		return v<min
			?min
			:v>max
				?max
				:v;
	}
	
	public static int clamp(int v, int min, int max) {
		return v<min
			?min
			:v>max
				?max
				:v;
	}
	
	public static long clamp(long v, long min, long max) {
		return v<min
			?min
			:v>max
				?max
				:v;
	}
}
