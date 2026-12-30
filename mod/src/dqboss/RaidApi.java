package dqboss;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Cửa công khai cho mod raid: gọi boss theo mã, không cần nghi thức, nơi chốn hay giờ giấc. */
public final class RaidApi {
	private RaidApi() {}

	/** Mod raid cắm vào: cất món quà của boss trong raid vào kho chung. true = đã cất hết; false = đưa phần còn lại cho người chơi như cũ. */
	public static java.util.function.BiPredicate<net.minecraft.server.level.ServerPlayer, net.minecraft.world.item.ItemStack> khoRaid = (p, s) -> false;

	public static final class Boss {
		private final Tran t;
		private boolean haDuoc;

		private Boss(Tran t) {
			this.t = t;
		}

		/** Trận còn trong sổ (kể cả lúc chunk tạm gỡ nạp). */
		public boolean conDau() {
			return !t.xong;
		}

		/** Người chơi hạ được nó (khác với tan, bị xoá). */
		public boolean biHa() {
			return haDuoc;
		}

		public String ten() {
			return t.loai.ten;
		}

		/** Màu chữ riêng của boss (RGB). */
		public int mauChu() {
			return t.loai.rgb;
		}

		public float mau() {
			return t.xong ? 0 : t.tyLeMau() * mauToiDa();
		}

		public float mauToiDa() {
			return t.boss == null ? 1 : t.boss.getMaxHealth();
		}

		/** null khi chunk chứa boss đang gỡ nạp hoặc trận đã xong. */
		public @Nullable Mob than() {
			return t.boss;
		}

		public void datTyLeMau(float tyLe) {
			t.tyLeMau = Math.min(1, tyLe);
			if (t.boss != null) t.boss.setHealth(Math.max(1, t.boss.getMaxHealth() * t.tyLeMau));
		}

		/** Sát thương từng người đã gây. */
		public java.util.Map<UUID, Float> gop() {
			return java.util.Map.copyOf(t.gop);
		}

		/** Biến mất: không rơi đồ, không thưởng. */
		public void tan() {
			if (t.xong) return;
			if (t.boss != null) Ve.hat(t.w, net.minecraft.core.particles.ParticleTypes.POOF, t.boss.position().add(0, 1, 0), 30, 0.8, 0.05);
			t.ketThuc();
		}
	}

	/** Đang có trận boss (kể cả boss trong raid) trong vòng 96 khối quanh chỗ này không: chặn dịch chuyển tới, chặn bay. */
	public static boolean coTranGan(ServerLevel w, Vec3 cho) {
		return SoTran.dang.values().stream().anyMatch(t -> t.w == w && t.nha.distanceTo(cho) < 96);
	}

	/** Mã các boss từ dữ liệu (dq2/boss) đang bật. Tách khỏi ma() vì raid cũ và Bảng Dự Án đọc vị trí trong ma() làm độ khó. */
	public static List<String> maDuLieu() {
		return LoaiBoss.duLieu().stream().filter(l -> CauHinh.cua(l).bat()).map(l -> l.ma).toList();
	}

	/** Mã các boss đang bật, xếp từ dễ tới khó. */
	public static List<String> ma() {
		return java.util.Arrays.stream(LoaiBoss.values()).filter(l -> CauHinh.cua(l).bat()).map(l -> l.ma).toList();
	}

	/**
	 * Gọi boss tại c. heMau, heSt, heToc nhân vào máu, sát thương, tốc độ. the: tag gắn thêm lên boss.
	 * Không tính vào toiDaTran, không biến mất khi vắng người, không lưu qua lần khởi động lại. Trả null nếu không gọi được.
	 */
	public static @Nullable Boss goi(String ma, ServerLevel w, Vec3 c, double heMau, double heSt, double heToc, String the) {
		return goi(ma, w, c, heMau, heSt, heToc, the, null);
	}

	/** suc: sổ Lì Đòn của phiên raid, để chết vì quái raid hay vì boss đều tính chung một sổ. */
	public static @Nullable Boss goi(String ma, ServerLevel w, Vec3 c, double heMau, double heSt, double heToc, String the, @Nullable SucBen suc) {
		return goi(ma, w, c, heMau, heSt, heToc, the, suc, false);
	}

	/** Như goi nhưng không quà: hạ được không nhận đồ, kinh nghiệm, tim, lần hạ đầu hay chiến tích. */
	public static @Nullable Boss goiKhongQua(String ma, ServerLevel w, Vec3 c, double heMau, double heSt, double heToc, String the) {
		return goi(ma, w, c, heMau, heSt, heToc, the, null, true);
	}

	private static @Nullable Boss goi(String ma, ServerLevel w, Vec3 c, double heMau, double heSt, double heToc, String the, @Nullable SucBen suc, boolean khongQua) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		if (l == null || !CauHinh.cua(l).bat()) return null;
		Boss[] ra = new Boss[1];
		Tran t = Tran.moi(l, w, c, x -> {
			x.raid = true;
			x.khongQua = khongQua;
			x.heMau = heMau;
			x.heSt = heSt;
			x.heToc = heToc;
			if (suc != null) {
				x.suc = suc;
				x.sucRaid = true;
			}
			ra[0] = new Boss(x);
			x.khiHa = () -> ra[0].haDuoc = true;
		});
		if (t == null) return null;
		if (t.boss != null) t.boss.addTag(the);
		t.noiLuc(0);
		Ve.am(w, c, l.tiengGam, 4, 0.7);
		Ve.hat(w, net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, c.add(0, 1, 0), 1, 0, 0);
		return ra[0];
	}
}
