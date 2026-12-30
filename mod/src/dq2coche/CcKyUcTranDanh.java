package dq2coche;

import com.google.gson.JsonObject;
import dq2coche.CcDaiVinhDanhBoss.LuatDai;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ký ức trận đánh: gọi bóng một boss mình đã hạ, vào thẳng giai đoạn muốn tập. Bóng không cho gì; ai ngã trong vòng thì đứng dậy ngay đầy máu,
 * ngã đủ số lần thì bóng tan. Điều mang về là kỷ lục ít dính đòn nhất, ghi riêng từng boss.
 */
public final class CcKyUcTranDanh implements CoChe {
	/** Phải xét trước mod cho gục (nó nghe ở "balm:high"): để nó xét trước thì mất vật tổ và cả nhóm nhận tin gục. */
	private static final Identifier PHA = Identifier.fromNamespaceAndPath("the-darkness", "ky_uc"), PHA_GUC = Identifier.fromNamespaceAndPath("balm", "high");
	/** Sau lượt của khung boss: tới đây thì đòn này thật sự hạ được bóng. */
	private static final Identifier PHA_SAU = Identifier.fromNamespaceAndPath("the-darkness", "ky_uc_ha");
	private static final List<BongKyUc> dang = new ArrayList<>();

	@Override
	public void mo(KhungCoChe k) {
		k.dongServer(dang::clear);
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(PHA, PHA_GUC);
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(PHA, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(PHA, (e, s, st) -> dang.isEmpty() || !(e instanceof ServerPlayer p) || !cuu(p, s)); // còn bóng thì còn đỡ, kể cả khi công tắc vừa tắt
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, PHA_SAU);
		ServerLivingEntityEvents.ALLOW_DEATH.register(PHA_SAU, (e, s, st) -> dang.isEmpty() || !(e instanceof Mob m) || !haBong(m));
		k.lopDon(d -> {
			if (d.nguoiDanh()) for (BongKyUc b : dang) if (b.laBong(d.doi())) b.gop.add(d.nguoi().getUUID());
			return 1; // chỉ ghi ai đã góp đòn
		});
		k.moiNguoi(10, p -> {
			if (dang.isEmpty() || !(cua(p) instanceof BongKyUc b) || !Guc.dangGuc(p)) return;
			Guc.ep(p, false); // dựng dậy trước, rồi mới hồi máu và tính một lần ngã
			b.dungDay(p);
		});
		k.biDanh((p, e, s, st) -> {
			if (!dang.isEmpty() && cua(p) instanceof BongKyUc b && b.chu.equals(p.getUUID()) && e.entityTags().stream().anyMatch(t -> t.startsWith("dqboss")) && st > 0) b.dinh++; // đỡ trọn bằng khiên thì không tính
		});
		k.trang("minecraft:echo_shard", (p, m) -> ve(k, p, m), (p, nut) -> {
			String[] x = nut.split(":");
			if (x[0].equals("tu")) k.nho(p, "tu", () -> new int[1])[0] = Integer.parseInt(x[1]);
			else if (x[0].equals("tan") && cua(p) instanceof BongKyUc b && b.chu.equals(p.getUUID())) b.dung = true;
			else if (x[0].equals("goi")) {
				String loi = goi(k, p, x[1], Integer.parseInt(x[2]));
				if (loi.isEmpty()) return;
				Chu.nhanh(p, loi, ChatFormatting.YELLOW);
			}
			k.moTrang(p);
		});
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		m.them(Khoi.the("Gọi bóng một boss bạn từng hạ để tập. Không có thưởng, ngã cũng không mất gì. Kỷ lục là số đòn dính ít nhất khi hạ trọn một mình từ giai đoạn 1, không ngã lần nào.").mon("minecraft:echo_shard").mau("aqua"));
		if (cua(p) instanceof BongKyUc b && b.chu.equals(p.getUUID())) m.nut("tan", "Cho bóng tan");
		List<JsonObject> ds = Kho2.tatCa("boss").values().stream().filter(b -> daHa(p, b.get("ma").getAsString())).toList();
		if (ds.isEmpty()) m.them(Khoi.dong("Chưa có ký ức nào. Hạ một boss của Miền Thắp Đêm rồi quay lại đây."));
		int tu = Math.clamp(k.nho(p, "tu", () -> new int[1])[0], 0, Math.max(0, ds.size() - 1));
		for (JsonObject b : ds.subList(tu, Math.min(ds.size(), tu + 8))) {
			String ma = b.get("ma").getAsString();
			long kl = HoSo.docSo(p, Mon2.khoa(k.khoa("kl." + ma)));
			Khoi x = Khoi.muc(Json2.chu(b, "ten", ma) + (kl == 0 ? ": chưa có kỷ lục" : kl == 1 ? ": sạch đòn" : ": dính ít nhất " + (kl - 1) + " đòn")).mon(kl == 1 ? "minecraft:nether_star" : "minecraft:echo_shard");
			for (int gd = 1; gd <= Math.min(3, soGd(ma)); gd++) x.nut("goi:" + ma + ":" + gd, "Giai đoạn " + gd);
			m.them(x);
		}
		if (tu > 0) m.nut("tu:" + Math.max(0, tu - 8), "Trang trước");
		if (tu + 8 < ds.size()) m.nut("tu:" + (tu + 8), "Trang sau");
	}

	/** Gọi bóng; trả câu giải thích khi không gọi được, rỗng khi đã gọi. */
	private String goi(KhungCoChe k, ServerPlayer p, String ma, int gd) {
		Vec3 cho = choTha(p, 7);
		if (!daHa(p, ma)) return "Bạn chưa hạ boss này lần nào.";
		if (cua(p) != null) return "Đang có bóng ở đây rồi.";
		String vuong = vuong(k, p, cho, 32);
		if (!vuong.isEmpty()) return vuong;
		if (!new BongKyUc(k, dang, ma, gd, p, cho).goi()) return "Bóng chưa hiện được ở đây, thử chỗ khác hoặc đợi trận gần đó xong.";
		k.hoi(p, "goi", k.nguyen("hoi", 600));
		return "";
	}

	/** Vì sao chưa gọi boss ra chỗ này được, rỗng là gọi được. Trong sân raid thì cấm hẳn: có trận khác ở đó thì trùm raid không ra. */
	static String vuong(KhungCoChe k, ServerPlayer p, @Nullable Vec3 cho, int tranhNha) {
		if (Guc.dangGuc(p) || !p.isAlive() || p.isSpectator()) return "Đứng dậy đã rồi hãy gọi.";
		if (!Bat.co("nd.boss")) return "Máy chủ đang đóng phần boss, lúc khác quay lại nhé.";
		if (p.level().dimension().identifier().toString().equals("thapdem:san")) return "Trong sân đấu thì không gọi thêm boss được.";
		if (k.conHoi(p, "goi") > 0) return "Đợi " + (k.conHoi(p, "goi") / 20 + 1) + " giây nữa.";
		String nha = BossApi.ganNha(p.level(), p.blockPosition(), k.nguyen("tranh_nha", tranhNha));
		return nha != null ? "Chỗ này " + nha + ", ra bãi trống hãy gọi." : cho == null ? "Trước mặt cần một khoảng đất trống, cao năm khối." : "";
	}

	/** Người sắp chết trong vòng ký ức thì dựng dậy, trả true. Lúc này máu đã về 0 nên isAlive sai, chỉ được hỏi chỗ đứng. */
	private boolean cuu(ServerPlayer p, DamageSource s) {
		try {
			if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
			for (BongKyUc b : dang) if (b.trongVong(p)) {
				b.dungDay(p);
				return true;
			}
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] ky uc: khong dung day duoc {}", p.getGameProfile().name(), e);
		}
		return false;
	}

	/** Bóng hết máu thì tan chứ không chết: chết thật là khung boss báo hạ boss, các cơ chế khác sẽ phát thưởng. Trả true khi đã lo xong. */
	/** Con này là bóng đang tập, không phải boss thật. Thẻ dqboss.khongqua không phân biệt được: mọi boss dữ liệu đều mang nó. */
	static boolean laBongTap(LivingEntity e) { return !dang.isEmpty() && dang.stream().anyMatch(b -> b.laBong(e)); }

	private boolean haBong(Mob m) {
		try {
			for (BongKyUc b : dang) if (b.laBong(m)) {
				m.setHealth(1); // còn sống thì khung mới dọn được thân
				b.ket(true, b.gop, "");
				Noi.boss.tan(b.tran);
				return true;
			}
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] ky uc: khong cho bong tan duoc", e);
		}
		return false;
	}

	private @Nullable BongKyUc cua(ServerPlayer p) {
		for (BongKyUc b : dang) if (b.trong(p) && b.ai.contains(p.getUUID())) return b;
		return null;
	}

	/** Boss dữ liệu đã làm xong và người này từng góp công hạ. */
	static boolean daHa(ServerPlayer p, String ma) {
		return Kho2.mot("boss", ma) instanceof JsonObject b && !Json2.co(b, "nhap", false) && HoSo.docSo(p, Mon2.khoa("boss2." + ma)) > 0;
	}

	static int soGd(String ma) {
		return Kho2.mot("boss", ma) instanceof JsonObject b && b.has("chi_so") ? Json2.nguyen(b.getAsJsonObject("chi_so"), "so_gd", 1) : 1;
	}

	/** Chỗ thả phía trước mặt, có sàn và đủ khoảng trống cho boss; null khi không có. */
	static @Nullable Vec3 choTha(ServerPlayer p, double xa) {
		ServerLevel w = p.level();
		double g = Math.toRadians(p.getYRot()), x = p.getX() - Math.sin(g) * xa, z = p.getZ() + Math.cos(g) * xa;
		for (int y = p.getBlockY() + 2; y >= p.getBlockY() - 4; y--) {
			BlockPos san = BlockPos.containing(x, y - 1, z);
			if (w.isLoaded(san) && w.getBlockState(san).isFaceSturdy(w, san, Direction.UP) && w.noCollision(new AABB(x - 1.2, y + 0.05, z - 1.2, x + 1.2, y + 4.5, z + 1.2))) return new Vec3(x, y, z);
		}
		return null;
	}

	/** Một bóng đang tập: người trong vòng, số lần ngã, số đòn dính; hết giờ, hết lượt ngã hoặc vắng người thì tan. */
	static final class BongKyUc {
		private final KhungCoChe k;
		private final List<BongKyUc> dang;
		private final UUID tran = UUID.randomUUID();
		private final String ma;
		private final int gd;
		private final ServerLevel w;
		private final Vec3 cho;
		final Set<UUID> ai = new HashSet<>(), gop = new HashSet<>();
		final UUID chu;
		boolean dung;
		int dinh;
		private int nga, giay;
		private boolean xong;

		BongKyUc(KhungCoChe k, List<BongKyUc> dang, String ma, int gd, ServerPlayer p, Vec3 cho) {
			this.k = k;
			this.dang = dang;
			this.ma = ma;
			this.gd = gd;
			this.cho = cho;
			w = p.level();
			chu = p.getUUID();
			ai.add(chu);
		}

		boolean goi() {
			if (!Noi.boss.goi(ma, w, cho, k.so("mau", 0.5), k.so("st", 1), tran, (ha, cong) -> ket(ha, cong, "Bóng bỏ đi")) || xong) return false;
			dang.add(this);
			Nhip2.lap(20, Integer.MAX_VALUE, i -> {
				boolean con = false;
				try {
					return con = nhip();
				} finally {
					if (!con) dang.remove(this); // nhịp lỗi thì vòng cũng phải khép, kẻo ai đứng đó cũng không chết được
				}
			});
			return true;
		}

		/** Quanh đây không có trận nào khác (khung chặn trong 96 khối), nên đúng thẻ và ở gần là đúng bóng này. */
		boolean laBong(LivingEntity e) {
			return e.level() == w && e.position().distanceTo(cho) < 96 && e.entityTags().contains("dqboss." + ma);
		}

		boolean trongVong(ServerPlayer p) {
			return w == p.level() && !p.isSpectator() && p.position().distanceTo(cho) <= k.so("tam", 48);
		}

		boolean trong(ServerPlayer p) {
			return p.isAlive() && trongVong(p);
		}

		private boolean nhip() {
			if (xong) return false;
			List<ServerPlayer> gan = w.players().stream().filter(this::trong).toList();
			gan.forEach(p -> ai.add(p.getUUID()));
			String vi = LuatKyUc.viSao(dung, !k.bat(), gan.isEmpty(), nga, k.nguyen("nga", 3), ++giay, k.nguyen("giay", 600));
			if (!vi.isEmpty()) {
				ket(false, Set.of(), vi);
				Noi.boss.tan(tran);
				return false;
			}
			double vao = LuatKyUc.mucVao(gd, CcKyUcTranDanh.soGd(ma));
			if (vao < 1) for (Mob m : w.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(cho)).inflate(16), x -> x.isAlive() && x.entityTags().contains("dqboss." + ma)))
				if (m.getHealth() > m.getMaxHealth() * vao + 0.5) m.setHealth((float) (m.getMaxHealth() * vao));
			return true;
		}

		/** Người ngã trong vòng thì đứng dậy ngay, đầy máu. */
		void dungDay(ServerPlayer p) {
			nga++;
			p.setHealth(p.getMaxHealth());
			p.clearFire();
			int tran = k.nguyen("nga", 3);
			Chu.nhanh(p, nga >= tran ? "Ngã đủ " + tran + " lần, bóng tan đây." : "Ngã lần " + nga + "/" + tran + ". Trong ký ức không mất gì, đứng dậy đánh tiếp.", ChatFormatting.AQUA);
		}

		private void ket(boolean ha, Set<UUID> cong, String vi) {
			if (xong) return;
			xong = true;
			dang.remove(this);
			for (UUID u : ai) if (!u.equals(chu) && w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer q) Chu.chat(q, (ha ? "Đã hạ bóng " : vi + ", bóng tan: ") + LuatDai.ten(ma) + ". Từ giờ ngã ở đây là ngã thật.", ChatFormatting.GRAY);
			if (!(w.getServer().getPlayerList().getPlayer(chu) instanceof ServerPlayer p)) return;
			String kh = Mon2.khoa(k.khoa("kl." + ma));
			long cu = HoSo.docSo(p, kh), moi = LuatKyUc.kyLuc(cu, ha && LuatKyUc.duKyLuc(gd, nga, chu, ai, cong), dinh);
			if (moi != cu) HoSo.ghiSo(p, kh, moi);
			Chu.chat(p, (ha ? "Đã hạ bóng " : vi + ", bóng tan: ") + LuatDai.ten(ma) + ". " + giay + " giây, dính " + dinh + " đòn, ngã " + nga + " lần." + (moi != cu ? " Kỷ lục mới của bạn." : ""), ha ? ChatFormatting.GREEN : ChatFormatting.GRAY);
		}
	}

	/** Phần tính của ký ức, không đụng game. */
	static final class LuatKyUc {
		/** Phần máu của bóng để đòn trúng kế tiếp đẩy nó sang giai đoạn gd (các ngưỡng chia đều); 1 là vào từ đầu. */
		static double mucVao(int gd, int soGd) {
			return gd <= 1 || soGd <= 1 ? 1 : 1 - (Math.min(gd, soGd) - 1) / (double) soGd;
		}

		/** Câu nói vì sao bóng tan, rỗng là tập tiếp. */
		static String viSao(boolean dung, boolean nghi, boolean vang, int nga, int tranNga, int giay, int tranGiay) {
			return dung ? "Đã cho dừng" : nghi ? "Ký ức vừa tạm nghỉ" : nga >= tranNga ? "Ngã đủ " + tranNga + " lần" : vang ? "Không còn ai trong vòng" : giay >= tranGiay ? "Hết giờ tập" : "";
		}

		/** Kỷ lục chỉ tính khi đi từ giai đoạn 1, không ngã, và cả người đứng trong vòng lẫn người góp đòn đều chỉ có mình chu. */
		static boolean duKyLuc(int gd, int nga, UUID chu, Set<UUID> trongVong, Set<UUID> gopDon) {
			return gd == 1 && nga == 0 && trongVong.stream().allMatch(chu::equals) && gopDon.stream().allMatch(chu::equals);
		}

		/** Kỷ lục cất dạng số đòn dính cộng 1, 0 là chưa có; du: lần tập này đủ điều kiện tính. */
		static long kyLuc(long cu, boolean du, int dinh) {
			return du && (cu == 0 || dinh + 1 < cu) ? dinh + 1 : cu;
		}
	}
}
