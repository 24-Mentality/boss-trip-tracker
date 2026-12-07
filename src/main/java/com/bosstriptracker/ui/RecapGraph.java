package com.bosstriptracker.ui;

import com.bosstriptracker.view.DeathRecapView;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;

/**
 * Hitpoints and prayer over the ticks before a death, with the damage taken in each tick as a bar. The death is at
 * the right edge.
 */
class RecapGraph extends JComponent
{
	static final Color HITPOINTS = new Color(224, 64, 64);
	static final Color PRAYER = new Color(80, 190, 235);
	private static final Color DAMAGE = new Color(224, 64, 64, 90);
	private static final Color GRID = new Color(255, 255, 255, 24);

	private final DeathRecapView recap;

	RecapGraph(DeathRecapView recap)
	{
		this.recap = recap;
		setToolTipText(UiFormat.tooltip("Your hitpoints (red) and prayer points (blue) over the last "
			+ String.format(java.util.Locale.ROOT, "%.1f", recap.seconds()) + " seconds, tick by tick, with the death at the"
			+ " right edge. The bars are the damage taken in each tick."));
	}

	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(10, 54);
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, 54);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			paint(g, recap, 0, 0, getWidth(), getHeight());
		}
		finally
		{
			g.dispose();
		}
	}

	/**
	 * Draws the graph into a rectangle; shared with the recap card.
	 */
	static void paint(Graphics2D g, DeathRecapView recap, int x, int y, int w, int h)
	{
		g.setColor(ColorScheme.DARK_GRAY_COLOR);
		g.fillRect(x, y, w, h);
		List<DeathRecapView.Point> points = recap.getPoints();
		if (points.isEmpty() || w < 8 || h < 8)
		{
			return;
		}
		int top = scale(recap);
		int left = x + 2;
		int right = x + w - 3;
		int bottom = y + h - 3;
		int height = h - 6;
		g.setColor(GRID);
		g.drawLine(x, bottom, x + w - 1, bottom);
		g.drawLine(x, bottom - height / 2, x + w - 1, bottom - height / 2);
		g.drawLine(x, bottom - height, x + w - 1, bottom - height);

		int n = points.size();
		int[] xs = new int[n];
		int[] hp = new int[n];
		int[] prayer = new int[n];
		for (int i = 0; i < n; i++)
		{
			xs[i] = n == 1 ? right : left + (int) Math.round((double) i * (right - left) / (n - 1));
			hp[i] = bottom - (int) Math.round((double) Math.min(top, points.get(i).getHitpoints()) * height / top);
			prayer[i] = bottom - (int) Math.round((double) Math.min(top, points.get(i).getPrayer()) * height / top);
			int damage = points.get(i).getDamage();
			if (damage > 0)
			{
				int bar = Math.max(2, (int) Math.round((double) Math.min(top, damage) * height / top));
				g.setColor(DAMAGE);
				g.fillRect(xs[i] - 1, bottom - bar, 3, bar);
			}
		}
		Object hint = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setStroke(new BasicStroke(1.3f));
		g.setColor(PRAYER);
		line(g, xs, prayer);
		g.setColor(HITPOINTS);
		line(g, xs, hp);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, hint);
	}

	private static void line(Graphics2D g, int[] xs, int[] ys)
	{
		if (xs.length == 1)
		{
			g.fillOval(xs[0] - 2, ys[0] - 2, 4, 4);
			return;
		}
		g.drawPolyline(xs, ys, xs.length);
	}

	/**
	 * The top of the graph: the larger of your levels, or anything above them that was reached (a boost).
	 */
	static int scale(DeathRecapView recap)
	{
		int top = Math.max(1, Math.max(recap.getMaxHitpoints(), recap.getMaxPrayer()));
		for (DeathRecapView.Point point : recap.getPoints())
		{
			top = Math.max(top, Math.max(point.getHitpoints(), point.getPrayer()));
		}
		return top;
	}
}
