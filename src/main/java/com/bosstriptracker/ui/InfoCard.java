package com.bosstriptracker.ui;

import java.util.*;
import javax.swing.*;

/**
 * A titled card of text lines, used for the dryness, egg and polish summaries.
 */
class InfoCard extends JPanel
{
	private final JPanel lines = UiFormat.column();

	InfoCard(String title)
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		UiFormat.card(this);
		add(UiFormat.heading(title));

		lines.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
		add(lines);
	}

	/**
	 * @param rows plain text, one line each; keep them short enough for the sidebar
	 */
	void setLines(List<String> rows)
	{
		List<String[]> withoutTooltips = new ArrayList<>();
		for (String row : rows)
		{
			withoutTooltips.add(new String[]{row, null});
		}
		setRows(withoutTooltips);
	}

	/**
	 * @param rows text and an optional hover explanation for each line
	 */
	void setRows(List<String[]> rows)
	{
		setRows(rows, null);
	}

	/**
	 * @param rows   text and an optional hover explanation for each line
	 * @param clicks what a click on each line does (null entries do nothing); null for no clickable lines
	 */
	void setRows(List<String[]> rows, List<Runnable> clicks)
	{
		lines.removeAll();
		for (int i = 0; i < rows.size(); i++)
		{
			String[] row = rows.get(i);
			JLabel label = new JLabel(row[0]);
			Runnable click = clicks == null || i >= clicks.size() ? null : clicks.get(i);
			if (click != null)
			{
				UiFormat.onClick(label, click);
			}
			label.setToolTipText(row[1] == null ? null : UiFormat.tooltip(row[1]));
			UiFormat.small(label, UiFormat.MUTED_TEXT.brighter());
			label.setAlignmentX(LEFT_ALIGNMENT);
			label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
			lines.add(label);
		}
		revalidate();
		repaint();
	}
}
