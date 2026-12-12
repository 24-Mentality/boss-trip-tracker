package com.bosstriptracker.view;

import java.util.*;
import lombok.*;

/**
 * What one type of tarnished item has polished into.
 */
@Value
public class PolishView
{
	String tarnishedName;
	int total;
	List<ItemView> outcomes;
}
