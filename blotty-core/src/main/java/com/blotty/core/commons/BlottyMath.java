/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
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
