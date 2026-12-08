package com.bosstriptracker.tracking;

import static org.junit.Assert.assertTrue;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import org.junit.Test;

public class HiscoreIconsTest
{
	/**
	 * The cards give a boss this plugin doesn't track its icon from the hiscores: every boss there has one.
	 */
	@Test
	public void everyBossOnTheHiscoresHasAnIcon()
	{
		int bosses = 0;
		for (HiscoreSkill skill : HiscoreSkill.values())
		{
			if (skill.getType() == HiscoreSkillType.BOSS)
			{
				bosses++;
				assertTrue(skill.getName(), skill.getSpriteId() > 0);
			}
		}
		assertTrue(bosses > 50);
	}
}
