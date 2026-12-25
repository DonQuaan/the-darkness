package dqchung;

import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

/** Viền sáng có màu cho thân boss: game lấy màu viền theo đội scoreboard, đội "dqboss.<màu>" chỉ đặt mỗi màu. */
public final class VienSang {
	private static final String DOI = "dqboss.";

	private VienSang() {}

	/** Trong 16 màu đội, màu gần rgb nhất. */
	public static TeamColor gan(int rgb) {
		TeamColor tot = TeamColor.WHITE;
		int it = Integer.MAX_VALUE;
		for (TeamColor c : TeamColor.values()) {
			int r = (c.rgb() >> 16 & 255) - (rgb >> 16 & 255), g = (c.rgb() >> 8 & 255) - (rgb >> 8 & 255), b = (c.rgb() & 255) - (rgb & 255);
			int d = r * r + g * g + b * b;
			if (d >= it) continue;
			it = d;
			tot = c;
		}
		return tot;
	}

	/** Vào đội đúng màu và bật sáng. Gọi lại nhiều lần không sao. */
	public static void bat(Entity than, int rgb) {
		Scoreboard sb = ((ServerLevel) than.level()).getScoreboard();
		TeamColor mau = gan(rgb);
		String ten = DOI + mau.getSerializedName();
		PlayerTeam doi = sb.getPlayerTeam(ten);
		if (doi == null) {
			doi = sb.addPlayerTeam(ten);
			doi.setColor(Optional.of(mau));
		}
		// datapack redstone-golem mỗi tick kéo mọi raider (ravager...) về đội của nó; tag này là chỗ nó chừa ra
		than.addTag("smithed.entity");
		if (sb.getPlayersTeam(than.getScoreboardName()) != doi) sb.addPlayerToTeam(than.getScoreboardName(), doi);
		than.setGlowingTag(true);
	}

	/** Gỡ khỏi đội và tắt sáng. Thân không ở đội của mình thì không đụng. */
	public static void tat(Entity than) {
		Scoreboard sb = ((ServerLevel) than.level()).getScoreboard();
		PlayerTeam doi = sb.getPlayersTeam(than.getScoreboardName());
		if (doi == null || !doi.getName().startsWith(DOI)) return;
		sb.removePlayerFromTeam(than.getScoreboardName(), doi);
		than.setGlowingTag(false);
	}

	/** Chỉ tắt cờ sáng, vẫn ở trong đội (boss đang lặn). */
	public static void tamTat(Entity than) {
		than.setGlowingTag(false);
	}

	/** Lúc mở server: bỏ tên còn sót lại trong đội (sập giữa trận thì không ai kịp gỡ). */
	public static void quet(MinecraftServer s) {
		Scoreboard sb = s.getScoreboard();
		for (PlayerTeam doi : sb.getPlayerTeams()) if (doi.getName().startsWith(DOI))
			for (String ten : List.copyOf(doi.getPlayers())) sb.removePlayerFromTeam(ten, doi);
	}
}
