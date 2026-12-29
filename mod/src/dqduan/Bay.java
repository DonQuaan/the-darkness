package dqduan;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SuKien;
import dqchung.TranCao;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Bay trong vùng nhà (thưởng chương 1 và 3). Chỉ gỡ quyền bay do chính mod này cấp: dấu "dqduan.bay" đi theo dữ liệu người chơi,
 * nên server sập lúc đang cấp thì lần vào sau vẫn biết mà gỡ.
 */
final class Bay {
	static final String THE = "dqduan.bay";
	/** Dấu "đang rơi" sau khi bị gỡ quyền bay giữa không trung; đi theo dữ liệu người chơi nên thoát rồi vào lại vẫn còn. */
	static final String THE_ROI = "dqduan.roi";
	private static final int ROI_CHAM = 300, GIA_HAN_KHI = 100;
	/** Sau khi trúng đòn: không bay chừng này tick. */
	private static final int SAU_DON = 200;

	record Vung(String chieu, int x1, int y1, int z1, int x2, int y2, int z2) {
		boolean chua(String o, Vec3 p) {
			return p.x >= x1 && p.x < x2 + 1 && p.y >= y1 && p.y < y2 + 1 && p.z >= z1 && p.z < z2 + 1 && o.equals(chieu);
		}
	}

	/** Vùng Căn cứ: các vùng bảo vệ trong config/quantri-vungbaove.json (đọc ở luồng khác mỗi phút). */
	static volatile List<Vung> canCu = List.of();
	private static final Map<UUID, Integer> TRUNG = new HashMap<>();

	private Bay() {}

	static void mo() {
		TRUNG.clear();
		canCu = docVung(FabricLoader.getInstance().getConfigDir().resolve("quantri-vungbaove.json"));
	}

	static List<Vung> docVung(Path f) {
		if (!Files.exists(f)) return List.of();
		try {
			List<Vung> ra = new ArrayList<>();
			for (var e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("vung")) {
				var o = e.getAsJsonObject();
				JsonArray a = o.getAsJsonArray("tu"), b = o.getAsJsonArray("den");
				ra.add(new Vung(o.get("chieu").getAsString(), Math.min(a.get(0).getAsInt(), b.get(0).getAsInt()), Math.min(a.get(1).getAsInt(), b.get(1).getAsInt()),
					Math.min(a.get(2).getAsInt(), b.get(2).getAsInt()), Math.max(a.get(0).getAsInt(), b.get(0).getAsInt()), TranCao.dinhVung(Math.max(a.get(1).getAsInt(), b.get(1).getAsInt())),
					Math.max(a.get(2).getAsInt(), b.get(2).getAsInt())));
			}
			return List.copyOf(ra);
		} catch (Exception e) {
			DqDuan.LOG.warn("[Bay] khong doc duoc {}: {}", f, e.toString());
			return canCu;
		}
	}

	static boolean trongVung(ServerPlayer p) {
		return trongVung(So.chieu(p.level()), p.position());
	}

	static boolean trongVung(String o, Vec3 p) {
		if (So.d.mo.contains("bay.cancu")) for (Vung v : canCu) if (v.chua(o, p)) return true;
		if (So.d.mo.contains("bay.vungnha")) {
			So.Xay x = Xay.cua(So.d.vungNha);
			if (x != null && new Vung(x.chieu, x.hop[0], -64, x.hop[2], x.hop[3], TranCao.dinhVung(TranCao.GOC), x.hop[5]).chua(o, p)) return true;
		}
		return false;
	}

	private static boolean dangRaid() {
		var t = SuKien.trangThaiRaid();
		return t == SuKien.TrangThaiRaid.BAO || t == SuKien.TrangThaiRaid.DANH;
	}

	/** Được bay lúc này không. */
	static boolean duocBay(ServerPlayer p) {
		if (!CongTac.bat("g2") || !CongTac.bat("g2.bay") || dangRaid() || !p.isAlive() || Guc.dangGuc(p) || !trongVung(p)) return false; // gục giữa trời mà còn bay thì treo lơ lửng, bạn không với tới để cứu
		Integer t = TRUNG.get(p.getUUID());
		if (t != null && p.level().getServer().getTickCount() - t < SAU_DON) return false;
		return !Cau.coBossGan(p.level(), p.position());
	}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % 1200 == 600) {
			Path f = FabricLoader.getInstance().getConfigDir().resolve("quantri-vungbaove.json");
			CompletableFuture.runAsync(() -> canCu = docVung(f));
		}
		if (s.getTickCount() % 10 != 0) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			xet(p);
			giuRoi(p); // không theo công tắc nào: đã gỡ giữa không trung thì phải đưa người ta xuống đất
		}
	}

	/** Người đang rơi sau khi mất quyền bay: gia hạn Rơi chậm tới khi đáp. Hết giữa chừng là game tính sát thương như rơi thường. */
	static void giuRoi(ServerPlayer p) {
		if (!p.entityTags().contains(THE_ROI)) return;
		if (!p.isAlive() || p.isCreative() || p.isSpectator() || p.getAbilities().mayfly || p.onGround() || p.isInWater() || p.isPassenger()) {
			p.removeTag(THE_ROI);
			return;
		}
		var e = p.getEffect(MobEffects.SLOW_FALLING);
		if (e == null || e.getDuration() < GIA_HAN_KHI) roiCham(p);
	}

	private static void roiCham(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ROI_CHAM, 0, false, true));
	}

	/** Cấp hoặc gỡ quyền bay cho một người theo chỗ họ đang đứng. */
	static void xet(ServerPlayer p) {
		if (p.isCreative() || p.isSpectator()) { // quyền bay lúc này là của game
			p.removeTag(THE);
			return;
		}
		var a = p.getAbilities();
		if (duocBay(p)) {
			if (a.mayfly) return; // đã có (của mod này hoặc của nơi khác)
			a.mayfly = true;
			p.addTag(THE);
			p.onUpdateAbilities();
			DqDuan.bao(p, "Được bay ở đây: nhấn nhảy 2 lần.", ChatFormatting.AQUA);
		} else if (p.entityTags().contains(THE)) thu(p);
	}

	/** Gỡ quyền bay đã cấp; đang lơ lửng thì cho rơi chậm. */
	static void thu(ServerPlayer p) {
		if (!p.removeTag(THE) || p.isCreative() || p.isSpectator()) return;
		var a = p.getAbilities();
		boolean dangBay = a.flying;
		a.mayfly = false;
		a.flying = false;
		p.onUpdateAbilities();
		// có quyền bay thì game không tính sát thương ngã: gỡ giữa không trung mà không cho rơi chậm là chết
		if (dangBay || !p.onGround()) {
			p.addTag(THE_ROI);
			roiCham(p);
			DqDuan.bao(p, "Hết được bay ở đây. Bạn đang rơi chậm.", ChatFormatting.GRAY);
		}
	}

	static void trungDon(ServerPlayer p) {
		TRUNG.put(p.getUUID(), p.level().getServer().getTickCount());
		if (p.entityTags().contains(THE)) thu(p);
	}

	static void khiRaid(SuKien.TrangThaiRaid moi) {
		if (DqDuan.may == null || (moi != SuKien.TrangThaiRaid.BAO && moi != SuKien.TrangThaiRaid.DANH)) return;
		for (ServerPlayer p : DqDuan.may.getPlayerList().getPlayers()) if (p.entityTags().contains(THE)) thu(p);
	}

	static void vao(ServerPlayer p) {
		if (p.entityTags().contains(THE)) thu(p); // server sập lúc đang cấp: gỡ rồi lượt xét sau cấp lại nếu còn đúng
	}

	static void roi(ServerPlayer p) {
		if (p.entityTags().contains(THE)) thu(p);
		TRUNG.remove(p.getUUID());
	}

	static void thuHet(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p.entityTags().contains(THE)) thu(p);
	}
}
