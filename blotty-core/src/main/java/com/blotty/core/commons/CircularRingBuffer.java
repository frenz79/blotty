package com.blotty.core.commons;

import java.util.ArrayList;
import java.util.List;

public class CircularRingBuffer<E> {
	private final int capacity;
	private final Object[] array;

	private int size = 0;
	private int head = 0;
	private int tail = -1;

	public CircularRingBuffer(int capacity){
		if (capacity <= 0){
			throw new IllegalArgumentException("Invalid capacity");
		}

		this.capacity = capacity;
		array = new Object[capacity];
	}

	// Insert an element
	public void add(E element){
		if (isFull()){
			head = (head + 1) % capacity;
			size--;
		}

		tail = (tail + 1) % capacity;
		array[tail] = element;
		size++;
	}

	// Remove and return the first element
	@SuppressWarnings("unchecked")
	public E get(){
		if (isEmpty()){
			throw new IllegalStateException("Empty Buffer");
		}

		Object element = array[head];
		array[head] = null;

		head = (head + 1) % capacity;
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
			out.add((E)array[(head + i) % capacity]);
		}
		return out;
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
		//
	}
}
