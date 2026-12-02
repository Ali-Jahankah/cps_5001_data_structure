package com.retailopt.algorithm;
import java.util.*;
/** Stable O(n log n) merge sort used to make ranking algorithm explicit. */
public final class MergeSort { private MergeSort(){} public static <T> List<T> sort(List<T> input,Comparator<T> c){if(input.size()<2)return new ArrayList<>(input);int m=input.size()/2;var a=sort(input.subList(0,m),c);var b=sort(input.subList(m,input.size()),c);var out=new ArrayList<T>();int i=0,j=0;while(i<a.size()&&j<b.size())out.add(c.compare(a.get(i),b.get(j))<=0?a.get(i++):b.get(j++));while(i<a.size())out.add(a.get(i++));while(j<b.size())out.add(b.get(j++));return out;} }
