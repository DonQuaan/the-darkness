package dqboss;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Xác lính: lính của trận gục xuống để lại một mảnh sáng. Bước qua thì nhặt, đòn kế tiếp đánh vào boss ăn thêm một phần máu.
 * Giai đoạn boss chưa gọi được lính thì lâu lâu tự rơi một mảnh, nên người chơi vẫn có thứ để chạy đi nhặt.
 */
final class LsXacLinh implements LuatSan {
	/** Mảnh nằm chừng này tick; mỗi người giữ tối đa; nhịp soát lính; boss chưa gọi được lính thì mỗi chừng này tick rơi một mảnh. */
	static final int SONG = 200, TOI_DA = 3, NHIP_LINH = 5, TU_ROI = 800;
	static final double TAM_NHAT = 1.2;
	/** Các khuôn chiêu đưa thêm quái ra sân. */
	private static final Set<String> KHUON_GOI = Set.of("goi_linh", "he_khien", "mam_hoi_mau");
	private static final Map<Tran, Cua> DANG = new HashMap<>();
	private static boolean daNghe;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		nghe();
		Cua c = new Cua(t, p.so("st"));
		DANG.put(t, c);
		return c;
	}

	/** Ở giai đoạn gd boss có chiêu gọi lính chưa, kể cả nằm trong chiêu ghép. */
	static boolean coGoiLinh(@Nullable JsonObject boss, int gd) {
		if (boss == null) return false;
		for (JsonObject c : Json2.ds(boss, "chieu")) {
			if (Json2.nguyen(c, "gd", 1) > gd) continue;
			if (KHUON_GOI.contains(Json2.chu(c, "modun", ""))) return true;
			if (c.has("ghep")) for (JsonElement g : c.getAsJsonArray("ghep")) if (KHUON_GOI.contains(g.getAsString())) return true;
		}
		return false;
	}

	/**
	 * So sổ lính đang theo (theo) với lính còn trong trận (nay), trả những con vừa rời trận vì bị hạ. Con rời trận cách khác (hết giờ,
	 * bị dọn) thì chỉ bỏ khỏi sổ.
	 */
	static <M> List<M> vuaHa(Map<UUID, M> theo, Map<UUID, M> nay, Predicate<M> biHa) {
		List<M> ra = new ArrayList<>();
		theo.entrySet().removeIf(e -> {
			if (nay.containsKey(e.getKey())) return false;
			if (biHa.test(e.getValue())) ra.add(e.getValue());
			return true;
		});
		theo.putAll(nay);
		return ra;
	}

	/**
	 * Lính vừa rời trận có phải bị hạ không. Game không cho lính của trận chết thật: đòn kết liễu để lại 1 máu rồi con lính biến mất
	 * (DqBoss.choChet). Con hết giờ thì song đã cạn; bóng phân thân chỉ có 1 máu tối đa nên không tính.
	 */
	static boolean biHa(int song, float mau, float mauToiDa) {
		return song > 0 && mauToiDa > 1 && mau <= 1;
	}

	/** Người lệch dx, dy, dz so với mảnh có chạm tới nó không. */
	static boolean chamToi(double dx, double dy, double dz) {
		return Math.hypot(dx, dz) <= TAM_NHAT && Math.abs(dy) <= 2;
	}

	/** Máu boss sau khi mảnh nổ: trừ st phần máu tối đa, không dưới 1, không qua vạch đổi giai đoạn (nguong là phần máu, 0 ở giai đoạn cuối). */
	static float sauManh(float mau, float toiDa, double st, float nguong) {
		float san = Math.max(1, toiDa * nguong);
		return Math.min(mau, Math.max(san, (float) (mau - toiDa * st)));
	}

	/** Số mảnh từng người đang giữ. */
	static final class Tui {
		private final Map<UUID, Integer> so = new HashMap<>();

		int con(UUID u) {
			return so.getOrDefault(u, 0);
		}

		/** false: đã đầy, mảnh để nguyên cho người khác. */
		boolean nhat(UUID u) {
			if (con(u) >= TOI_DA) return false;
			so.merge(u, 1, Integer::sum);
			return true;
		}

		boolean dung(UUID u) {
			if (con(u) == 0) return false;
			so.computeIfPresent(u, (k, v) -> v > 1 ? v - 1 : null);
			return true;
		}

		void giuLai(Predicate<UUID> con) {
			so.keySet().removeIf(u -> !con.test(u));
		}
	}

	private static void nghe() {
		if (daNghe) return;
		// đăng ký ở tick sau: dung() có thể chạy đúng lúc bảng tin đang duyệt danh sách người nghe
		Nhip2.sau(1, () -> {
			if (daNghe) return;
			daNghe = true;
			DlNghe.them(new DlNghe.NgheTran() {
				@Override
				public void danh(Tran t, ServerPlayer p, DamageSource s, float st) {
					Cua c = DANG.get(t);
					if (c != null) c.danh(p, s);
				}
			});
			ServerLifecycleEvents.SERVER_STOPPED.register(sv -> DANG.clear());
		});
	}

	private record Manh(Vec3 c, Entity vat, int het) {}

	private static final class Cua implements Dang {
		private final Tran t;
		private final double st;
		private boolean coLinh;
		private int gdDaXet = -1;
		private final Tui tui = new Tui();
		private final Map<UUID, Tran.Linh> theo = new HashMap<>();
		private final List<Manh> ds = new ArrayList<>();
		private int dem, choRoi;
		private boolean daNhac;

		Cua(Tran t, double st) {
			this.t = t;
			this.st = st;
		}

		@Override
		public void nhip(int tuoi) {
			dem++;
			if (dem % NHIP_LINH == 0) soatLinh();
			if (gdDaXet != t.gd) {
				gdDaXet = t.gd;
				coLinh = coGoiLinh(Kho2.mot("boss", t.loai.ma), t.gd);
			}
			if (!coLinh && !t.gan.isEmpty() && ++choRoi >= TU_ROI) {
				choRoi = 0;
				List<Vec3> c = LsCayHoi.cho(t, 1, 3, 8, 0, x -> true);
				roi(c.isEmpty() ? t.nha : c.getFirst());
			}
			for (Manh m : List.copyOf(ds)) {
				if (dem >= m.het) bo(m);
				else if (dem % 10 == 0) Ve.hat(t.w, ParticleTypes.END_ROD, m.c.add(0, 0.6, 0), 2, 0.2, 0.01);
			}
			if (dem % 2 == 0 && !ds.isEmpty()) nhat();
			// người giả chỉ có trong danh sách của thế giới, người sang chiều khác chỉ còn trong danh sách của server
			if (dem % 100 == 0) tui.giuLai(u -> t.w.getPlayerByUUID(u) != null || t.w.getServer().getPlayerList().getPlayer(u) != null);
		}

		private void soatLinh() {
			for (Tran.Linh l : vuaHa(theo, t.linh, x -> biHa(x.song, x.m.getHealth(), x.m.getMaxHealth()))) roi(l.m.position());
		}

		/** Để một mảnh sáng xuống chỗ c (trên cạn thì hạ xuống mặt sàn). */
		private void roi(Vec3 c) {
			if (t.loai.kieu != LoaiBoss.Kieu.BOI) c = Ve.tren(t.w, c);
			Entity e = t.vat(Ve.mon(t.w, "amethyst_shard", c.add(0, 0.35, 0), 0, 0.7), SONG);
			ds.add(new Manh(c, e, dem + SONG));
			Ve.am(t.w, c, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 1.4);
			Ve.hat(t.w, ParticleTypes.END_ROD, c.add(0, 0.5, 0), 10, 0.3, 0.03);
			if (daNhac || t.gan.isEmpty()) return;
			daNhac = true;
			for (ServerPlayer p : t.gan) Chu.chat(p, "Mảnh sáng vừa rơi. Bước qua để nhặt, đòn kế tiếp của bạn vào boss sẽ mạnh thêm.", ChatFormatting.AQUA);
		}

		private void bo(Manh m) {
			t.boVat(m.vat);
			ds.remove(m);
		}

		private void nhat() {
			for (Manh m : List.copyOf(ds)) for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || Guc.dangGuc(p) || !chamToi(p.getX() - m.c.x, p.getY() - m.c.y, p.getZ() - m.c.z)) continue;
				if (!tui.nhat(p.getUUID())) continue;
				bo(m);
				Ve.am(t.w, m.c, SoundEvents.ITEM_PICKUP, 1, 1.2);
				Chu.nhanh(p, "Đã nhặt mảnh sáng (" + tui.con(p.getUUID()) + "/" + TOI_DA + "), đánh boss để dùng", ChatFormatting.AQUA);
				break;
			}
		}

		void danh(ServerPlayer p, DamageSource s) {
			Mob b = t.boss;
			// thú nuôi đánh và gai giáp tự bật không tốn mảnh
			if (s.getEntity() != p || s.is(DamageTypes.THORNS) || b == null || !b.isAlive() || t.xong || tui.con(p.getUUID()) == 0) return;
			float moi = sauManh(b.getHealth(), b.getMaxHealth(), st, t.loai.nguong(t.gd));
			if (moi >= b.getHealth() || !tui.dung(p.getUUID())) return; // boss đang đứng ngay vạch: giữ mảnh cho đòn sau
			b.setHealth(moi);
			Ve.vo(t.w, b.position(), Blocks.AMETHYST_CLUSTER, 2, 0.8);
			Ve.hat(t.w, ParticleTypes.END_ROD, t.bung(), 24, 0.6, 0.15);
			Chu.nhanh(p, "Mảnh sáng nổ vào boss, còn " + tui.con(p.getUUID()) + " mảnh", ChatFormatting.GOLD);
		}

		@Override
		public void don() {
			List.copyOf(ds).forEach(this::bo);
			theo.clear();
			tui.giuLai(u -> false);
			DANG.remove(t, this);
			KhoiTam.go(t.id);
		}
	}
}
