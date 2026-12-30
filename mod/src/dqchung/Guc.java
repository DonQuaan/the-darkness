package dqchung;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.blay09.mods.hardcorerevival.api.HardcoreRevivalAPI;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Đang gục (mod Hardcore Revival): hết máu mà chưa chết, nằm đợi bạn tới cứu. Người gục vẫn isAlive và không ăn đòn, nên chỗ nào hỏi
 * "còn đánh được không" thì phải hỏi thêm ở đây. Mọi mod nhà chỉ hỏi qua lớp này.
 */
public final class Guc {
	/** Câu trả lời cho mọi lệnh và nút đưa đi khi đang gục. */
	public static final String CHUA_DUNG = "Bạn đang gục, chưa dùng được. Đợi bạn bè tới cứu nhé.";
	/** Thiếu mod thì không ai gục. Java chỉ nạp lớp của mod lúc lệnh gọi nó chạy lần đầu, nên thiếu jar cũng không văng. */
	private static final boolean CO = FabricLoader.getInstance().isModLoaded("hardcorerevival");

	/** Trong tầm này thì chỉ hướng để chạy bộ tới, xa hơn thì đưa nút. */
	private static final int GAN = 128;
	private static final String[] HUONG = {"bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc"};
	/** Đang gục và cả nhóm đã được báo. */
	private static final Set<UUID> DA_BAO = new HashSet<>();

	private Guc() {}

	static void tick(MinecraftServer s) {
		if (CO && s.getTickCount() % 10 == 0) bao(s.getPlayerList().getPlayers());
	}

	/** Đòn làm gục chỉ ghi ở log máy chủ. */
	public static void ghiDo(Component cau) {
		DqChung.LOG.info("[Guc] do: {}", cau.getString());
	}

	/** Ai vừa gục thì mỗi người khác nhận một dòng. Đứng dậy, chết hẳn hoặc thoát thì ra khỏi sổ, lần sau báo lại. */
	static void bao(List<ServerPlayer> ds) {
		DA_BAO.removeIf(id -> ds.stream().noneMatch(p -> p.getUUID().equals(id) && dangGuc(p)));
		for (ServerPlayer p : ds) {
			if (!dangGuc(p) || !DA_BAO.add(p.getUUID())) continue;
			DqChung.LOG.info("[Guc] {} guc o {} {}", p.getGameProfile().name(), p.level().dimension().identifier(), p.blockPosition().toShortString());
			for (ServerPlayer q : ds) if (q != p) q.sendSystemMessage(cau(p, q));
		}
	}

	private static Component cau(ServerPlayer p, ServerPlayer q) {
		String ten = p.getGameProfile().name();
		if (p.level() == q.level() && p.distanceTo(q) <= GAN) {
			return DqChung.hien("⚠ " + ten + " vừa gục, cách bạn " + Math.max(1, Math.round(p.distanceTo(q))) + " khối về phía " + huong(q, p)
				+ ". Tới sát, nhìn vào người nằm, giữ chuột phải 2 giây để đỡ dậy (còn " + Math.ceilDiv(HardcoreRevivalAPI.getKnockoutTicksLeft(p), 20) + " giây).", ChatFormatting.GOLD);
		}
		MutableComponent c = DqChung.hien("⚠ " + ten + " vừa gục ở xa.", ChatFormatting.GOLD);
		if (LenhChoi.co("dq toi") && q.isAlive() && !dangGuc(q)) { // "dq toi" không cấm lúc raid hay đánh boss, chỉ từ chối người đã chết hoặc đang gục
			c.append(Component.literal(" [Tới cứu]").withStyle(x -> x.withColor(ChatFormatting.AQUA).withInsertion(DqChung.HIEN).withClickEvent(new ClickEvent.RunCommand("/dq toi " + ten))));
		}
		return c;
	}

	/** Hướng từ chỗ này nhìn tới chỗ kia; gần như thẳng đứng thì nói trên hoặc dưới. */
	static String huong(Entity tu, Entity toi) {
		double x = toi.getX() - tu.getX(), y = toi.getY() - tu.getY(), z = toi.getZ() - tu.getZ();
		if (Math.abs(y) > Math.hypot(x, z)) return y > 0 ? "trên" : "dưới";
		return HUONG[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(x, -z)) / 45), 8)]; // bắc là -Z, đông là +X
	}

	/** Hết giờ mà không ai cứu thì mod cho chết thật rồi mới gỡ cờ, nên hỏi cả isAlive: đang chết không phải đang gục. */
	public static boolean dangGuc(ServerPlayer p) {
		return CO && p.isAlive() && HardcoreRevivalAPI.isKnockedOut(p);
	}

	/**
	 * Gọi thẳng mod ấy, rồi trả lời có đúng như ý không. guc = false: dựng người đang gục dậy, dùng được trong game (Tế Tư, bùa, đưa về khi xong trận);
	 * guc = true: chỉ cho bộ tự kiểm.
	 */
	public static boolean ep(ServerPlayer p, boolean guc) {
		if (!CO) return false;
		if (guc) HardcoreRevivalAPI.knockout(p, p.damageSources().generic());
		else if (HardcoreRevivalAPI.isKnockedOut(p)) HardcoreRevivalAPI.wakeup(p, false);
		return dangGuc(p) == guc;
	}
}
