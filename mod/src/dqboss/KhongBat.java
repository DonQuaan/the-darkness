package dqboss;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Con nào đồ bắt, nhốt, bế (dây moblassos, vòng Arcana Novum, Carry On) phải chừa: bắt được là trận mất boss, thả ra lại thành boss thứ hai; dân làng, golem của máy farm mất đi thì máy đứng. */
public final class KhongBat {
	private KhongBat() {}

	/** Boss và lính của boss, quái raid, quái tinh nhuệ, hung thần, con vật dựng sẵn trong máy farm: nhận theo nhãn. */
	public static boolean la(Entity m) {
		for (String t : m.entityTags()) if (t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dq2raid") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.tinhnhue") || t.startsWith("dqquai.hang.hungthan") || t.startsWith("dqmay.")) return true;
		return false;
	}

	/** Báo vì sao không bắt được; con của máy farm có câu riêng. */
	public static void bao(Player ai, Entity m, String chu) {
		for (String t : m.entityTags()) if (t.startsWith("dqmay.")) chu = "Con này là của máy farm nên không mang đi được.";
		ai.sendOverlayMessage(Component.literal(chu).withStyle(x -> x.withColor(ChatFormatting.RED).withInsertion("qt:hien")));
	}
}
