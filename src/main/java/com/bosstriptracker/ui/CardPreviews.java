package com.bosstriptracker.ui;

import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedSection;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The three share cards as Customize previews them: made once from the account's trips and RuneLite's records, with
 * their icons, then drawn again for each choice. No hiscore ranks are looked up for a preview.
 */
public final class CardPreviews
{
	public enum Kind
	{
		YEAR,
		MONTH,
		ALL_TIME,
	}

	private final Wrapped year;
	private final String yearMissing;
	private final Wrapped month;
	private final String monthMissing;
	private final AllTimePvm allTime;
	private final String allTimeMissing;
	/**
	 * Whether an exported card looks up its hiscore ranks (the Wise Old Man setting), which a preview doesn't.
	 */
	private final boolean ranksOnExport;
	final Map<Integer, Image> items = new ConcurrentHashMap<>();
	final Map<Integer, Image> sprites = new ConcurrentHashMap<>();

	/**
	 * @param yearMissing why there is no year card, when there is none; likewise the others
	 */
	public CardPreviews(Wrapped year, String yearMissing, Wrapped month, String monthMissing, AllTimePvm allTime, String allTimeMissing,
		boolean ranksOnExport)
	{
		this.year = year;
		this.yearMissing = yearMissing;
		this.month = month;
		this.monthMissing = monthMissing;
		this.allTime = allTime;
		this.allTimeMissing = allTimeMissing;
		this.ranksOnExport = ranksOnExport;
	}

	boolean isRanksOnExport()
	{
		return ranksOnExport;
	}

	Wrapped wrapped(Kind kind)
	{
		return kind == Kind.YEAR ? year : kind == Kind.MONTH ? month : null;
	}

	boolean has(Kind kind)
	{
		return kind == Kind.ALL_TIME ? allTime != null : wrapped(kind) != null;
	}

	/**
	 * @return why there is no such card, e.g. too few trips in the month
	 */
	String missing(Kind kind)
	{
		return kind == Kind.YEAR ? yearMissing : kind == Kind.MONTH ? monthMissing : allTimeMissing;
	}

	/**
	 * @param fallback what to call it when there is no such card
	 * @return the card's period as its tab shows it: "2026", "December 2026", "All-time"
	 */
	String tabName(Kind kind, String fallback)
	{
		Wrapped card = wrapped(kind);
		if (kind == Kind.ALL_TIME)
		{
			return "All-time";
		}
		return card == null ? fallback : card.getTitle().replace(" Wrapped", "");
	}

	/**
	 * @return every icon the cards draw, whatever is chosen
	 */
	Set<Integer> itemIcons()
	{
		Set<Integer> ids = new LinkedHashSet<>();
		for (Kind kind : new Kind[]{Kind.YEAR, Kind.MONTH})
		{
			if (wrapped(kind) != null)
			{
				ids.addAll(WrappedRenderer.itemIcons(wrapped(kind)));
			}
		}
		if (allTime != null)
		{
			ids.addAll(AllTimePvmRenderer.itemIcons(allTime));
		}
		return ids;
	}

	Set<Integer> spriteIcons()
	{
		Set<Integer> ids = new LinkedHashSet<>();
		for (Kind kind : new Kind[]{Kind.YEAR, Kind.MONTH})
		{
			if (wrapped(kind) != null)
			{
				ids.addAll(WrappedRenderer.spriteIcons(wrapped(kind)));
			}
		}
		if (allTime != null)
		{
			ids.addAll(AllTimePvmRenderer.spriteIcons(allTime));
		}
		return ids;
	}

	/**
	 * Draws a card as it would be exported with these choices. Any thread.
	 *
	 * @return the image, or null when there is no such card
	 */
	BufferedImage render(Kind kind, Set<WrappedSection> hidden, CardShape shape, boolean tiles)
	{
		ZoneId zone = ZoneId.systemDefault();
		if (kind == Kind.ALL_TIME)
		{
			return allTime == null ? null
				: new AllTimePvmRenderer(zone).render(allTime.without(hidden).withDropTiles(tiles), shape, items::get, sprites::get);
		}
		Wrapped card = wrapped(kind);
		return card == null ? null
			: new WrappedRenderer(zone).render(card.without(hidden).withDropTiles(tiles), shape, items::get, sprites::get);
	}

	/**
	 * @return which highlights the year or month card could show, and which it lists with these choices; null for the
	 * all-time card or a card there isn't
	 */
	WrappedRenderer.HighlightState highlights(Kind kind, Set<WrappedSection> hidden)
	{
		Wrapped card = wrapped(kind);
		if (card == null)
		{
			return null;
		}
		WrappedRenderer renderer = new WrappedRenderer(ZoneId.systemDefault());
		WrappedRenderer.HighlightState all = renderer.highlightState(card);
		WrappedRenderer.HighlightState shown = renderer.highlightState(card.without(hidden));
		return new WrappedRenderer.HighlightState(all.available, shown.listed);
	}

	/**
	 * The cards are drawn at twice their size: half is their own size, at which their pixel fonts are crisp.
	 */
	static BufferedImage half(BufferedImage image)
	{
		int width = Math.max(1, image.getWidth() / 2);
		int height = Math.max(1, image.getHeight() / 2);
		BufferedImage half = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = half.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.drawImage(image, 0, 0, width, height, null);
		}
		finally
		{
			g.dispose();
		}
		return half;
	}
}
