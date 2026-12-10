package com.blotty.core.commons;

public class BlottyMath {

	public static double clamp(double v, double min, double max) {
		return v<min
			?min
			:v>max
				?max
				:v;
	}
}
