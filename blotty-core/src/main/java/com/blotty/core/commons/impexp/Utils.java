package com.blotty.core.commons.impexp;

import java.util.BitSet;

public class Utils {

	public static String marshall(BitSet s) {
		if (s==null) return "";		
		StringBuilder str = new StringBuilder(s.length()+"[");
		if (s.length()>0) {
			for (int i=s.nextSetBit(0); i>=0; i = s.nextSetBit(i)) {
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
	   
	    String[] bitSets = s.substring(start+1, s.indexOf(']')).split(",");
	    for (int i=0; i<bitSets.length; i++) {
	    	bs.set(i, Boolean.valueOf(bitSets[i]));
	    }	    
	    return bs;
	}
}
