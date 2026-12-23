/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import java.util.BitSet;

public class Utils {

	public static String marshall(BitSet s) {
		if (s==null) return "";		
		StringBuilder str = new StringBuilder(s.size()+"[");
		if (s.length()>0) {
			for (int i=s.nextSetBit(0); i>=0; i = s.nextSetBit(i+1)) {
				str.append(i).append(',');
			}
			str.setLength(str.length()-1);
		}
		return str.append("]").toString();
	}
	
	public static BitSet unMarshall(String s) {
		int start = s.indexOf('[');
		if (start<0) return null;
		
		int size = Integer.valueOf(s.substring(0, start));
	    BitSet bs = new BitSet(size);
	   
	    String values = s.substring(start+1, s.indexOf(']'));
	    if (values.isBlank()) {
	    	return bs;
	    }
	    
	    String[] bitSets = values.split(",");
	    for (int i=0; i<bitSets.length; i++) {
	    	bs.set(Integer.valueOf(bitSets[i]));
	    }	    
	    return bs;
	}
}
