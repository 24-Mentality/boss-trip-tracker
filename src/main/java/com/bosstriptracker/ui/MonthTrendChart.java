package com.bosstriptracker.ui;

import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.Words;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import javax.swing.ToolTipManager;
import net.runelite.client.ui.ColorScheme;

/**
 * Net profit per kill (above) and supply cost per kill (below) for each of the last months, newest on the right;
 * hovering a month shows its figures.
 */
class MonthTrendChart extends JPanel
{
	static final int MAX_MONTHS = 12;
	static final Color SUPPLY_COLOR = new Color(230, 159, 0);
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
	private static final int PAD = 4;

	private List<InsightsView.Month> months = Collections.emptyList();
	private Words words = Words.KILLS;

	MonthTrendChart()
	{
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setPreferredSize(new Dimension(0, 64));
		ToolTipManager.sharedInstance().registerComponent(this);
	}

	/**
	 * @param all months with kills, oldest first
	 */
	void setMonths(List<InsightsView.Month> all, Words words)
	{
		months = all.subList(Math.max(0, all.size() - MAX_MONTHS), all.size());
		this.words = words;
		repaint();
	}

	@Override
	public String getToolTipText(MouseEvent e)
	{
		if (months.isEmpty())
		{
			return null;
		}
		double slot = (double) (getWidth() - PAD * 2) / months.size();
		int i = (int) Math.floor((e.getX() - PAD) / slot);
		return i < 0 || i >= months.size() ? null : tooltip(i);
	}

	/**
	 * E.g. "Nov 2026 · 412 kills", "Net per kill: 84,100 gp", "Supplies per kill: 12,300 gp".
	 */
	String tooltip(int i)
	{
		InsightsView.Month month = months.get(i);
		String unit = words.getUnit();
		return "<html>" + MONTH.format(month.getMonth()) + " · " + words.count(month.getKills()) + "<br>"
			+ strip(UiFormat.pair("Net per " + unit, UiFormat.fullGp(month.netPerKill()), UiFormat.profitColor(month.netPerKill())))
			+ "<br>" + strip(UiFormat.pair("Supplies per " + unit, UiFormat.fullGp(month.supplyPerKill()))) + "</html>";
	}

	private static String strip(String html)
	{
		return html.replace("<html>", "").replace("</html>", "");
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		super.paintComponent(g);
		if (months.isEmpty())
		{
			return;
		}
		int width = getWidth() - PAD * 2;
		int height = getHeight() - PAD * 2;
		// The lower third is the supply bars, growing down from the divider; net bars sit on a zero line above it
		int supplyHeight = height / 3;
		int netHeight = height - supplyHeight - 2;
		long maxNet = 0;
		long minNet = 0;
		long maxSupply = 1;
		for (InsightsView.Month month : months)
		{
			maxNet = Math.max(maxNet, month.netPerKill());
			minNet = Math.min(minNet, month.netPerKill());
			maxSupply = Math.max(maxSupply, month.supplyPerKill());
		}
		double range = Math.max(1, maxNet - minNet);
		int zeroY = PAD + (int) Math.round(netHeight * (maxNet / range));
		int dividerY = PAD + netHeight + 1;
		double slot = (double) width / months.size();
		int barWidth = Math.max(1, (int) Math.floor(slot) - 2);
		for (int i = 0; i < months.size(); i++)
		{
			InsightsView.Month month = months.get(i);
			int x = PAD + (int) Math.round(i * slot) + 1;
			long net = month.netPerKill();
			int netBar = (int) Math.round(netHeight * (Math.abs(net) / range));
			g.setColor(UiFormat.profitColor(net));
			g.fillRect(x, net >= 0 ? zeroY - netBar : zeroY, barWidth, Math.max(1, netBar));
			int supplyBar = (int) Math.round((supplyHeight - 1) * ((double) month.supplyPerKill() / maxSupply));
			g.setColor(SUPPLY_COLOR);
			g.fillRect(x, dividerY + 1, barWidth, Math.max(1, supplyBar));
		}
		g.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
		g.drawLine(PAD, zeroY, PAD + width, zeroY);
		g.drawLine(PAD, dividerY, PAD + width, dividerY);
	}
}
