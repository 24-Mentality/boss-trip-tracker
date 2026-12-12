package com.bosstriptracker.ui;

import java.awt.*;
import javax.swing.*;

/**
 * A panel for a column of cards: it stretches across the column's width but never grows taller than it asks to be.
 */
class WidePanel extends JPanel
{
	WidePanel()
	{
	}

	WidePanel(LayoutManager layout)
	{
		super(layout);
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
