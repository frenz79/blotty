/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.commons;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;

/**
 * Fixed-capacity circular buffer.
 * When full, adding a new element overwrites the oldest.
 * Not thread-safe.
 * (Uses pow2 capacity so "% capacity" can be replaced by "& mask")
 */
public class CircularRingBuffer<E> {
	
	private final int mask;
	private final int capacity;
	private final Object[] array;

	private int size = 0;
	private int head = 0;
	private int tail = -1;

	public CircularRingBuffer(int capacity){
	    if (capacity <= 0 ||
	        (capacity & (capacity - 1)) != 0) {
	
	        throw new IllegalArgumentException(
	            "Capacity must be a power of 2"
	        );
	    }
	
	    this.capacity = capacity;
	    this.mask = capacity - 1;
	    this.array = new Object[capacity];
	}

	// Insert an element
	public void add(E element) {
	    tail = (tail + 1) & mask;
	    array[tail] = element;
	
	    if (size == capacity) {
	        head = (head + 1) & mask;
	    } else {
	        size++;
	    }
	}

	// Remove and return the first element
	@SuppressWarnings("unchecked")
	public E get(){
		if (isEmpty()){
			throw new IllegalStateException("Empty Buffer");
		}

		Object element = array[head];
		array[head] = null;

		head = (head + 1) & mask;
		size--;
		return (E)element;
	}

	// Retrieve the first element without removing it
	@SuppressWarnings("unchecked")
	public E peek(){
		if (isEmpty()){
			throw new IllegalStateException("Empty Buffer");
		}
		return (E)array[head];
	}

	@SuppressWarnings("unchecked")
	public List<E> toList(){
		List<E> out = new ArrayList<>(size);
		for (int i=0; i<size; i++) {
			out.add((E) array[(head + i) & mask]);
		}
		return out;
	}

	public int capacity() {
	    return capacity;
	}
	
	public boolean isEmpty(){
		return size == 0;
	}

	public boolean isFull(){
		return size == capacity;
	}

	public int size(){
		return size;
	}

	public void close() {
		clear();
	}

	public void clear() {
	    Arrays.fill(array, null);
	    size = 0;
	    head = 0;
	    tail = -1;
	}
}
