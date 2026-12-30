package dqboss;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import dq2nen.Chu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Đỡ khiên đúng lúc: boss giơ tay, vạch sáng chỉ về phía sắp chém, vòng sáng là tầm chém. Chuông reo và vạch hoá trắng là
 * lúc giơ khiên. Không có khiên thì lùi quá bốn khối. Khiên giơ sẵn từ lâu chỉ đỡ được một nửa.
 */
final class MdDoKhien implements MoDun {
	/** Tầm nhát chém, đo ngang từ tâm boss. */
	static final double TAM = 4;
	/** Áp sát tới còn chừng này thì đứng lại. */
	static final double TOI = 2.5;
	/** Khiên giơ lên 5 tick mới ăn đòn: ai giơ sát nhịp được chờ chừng ấy. */
	static final int CHO = 5;
	/** Số tick boss khựng khi bị đỡ sạch. */
	static final int KHUNG = 10;
	private static final int NGHI = 6;
	private static final int TRANG = 0xFFFFFF;
	/** Vạch trắng nằm cao hơn vạch màu chừng này, cùng độ cao thì hai tấm nhấp nháy chồng nhau. */
	private static final double NANG = 0.03;

	enum Ket {
		HUT, TRUNG, SACH, MUON, CHO_KHIEN
	}

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int nhat = l.p.nguyen("nhat"), cua = l.p.nguyen("cua");
		int bao = Mau.bao(t, l.bao);
		return new Chieu.Dien() {
			/** Tick bắt đầu giơ khiên của những người đang giơ. */
			private final Map<UUID, Integer> gio = new HashMap<>();
			/** Người đã ở trong sân lúc vạch còn đang báo: ai vào muộn thì nhát này chừa ra. */
			private final Set<UUID> thay = new HashSet<>();
			/** Người giơ sát nhịp, khiên chưa kịp ăn đòn. */
			private final Set<UUID> cho = new HashSet<>();
			private @Nullable Entity vach, sang;
			private Vec3 huong = new Vec3(0, 0, 1);
			private boolean apSat;
			private int lan, dau, khungHet;

			@Override
			public boolean tick(int i) {
				ghiKhien(i);
				int u = i - dau;
				if (u < 0) return true;
				if (u == 0 && !mo()) return false;
				if (u < bao) {
					baoTruoc(u);
					return true;
				}
				if (u == bao) chem(i);
				else xetCho(u - bao >= CHO, i);
				if (!cho.isEmpty() || i < khungHet) return true;
				if (++lan >= nhat) return false;
				dau = i + NGHI;
				return true;
			}

			private void ghiKhien(int i) {
				for (ServerPlayer p : t.gan) {
					// ghi đè mỗi tick: boss choáng thì tick của chiêu đứng lại còn tay vẫn giơ, giữ mốc cũ sẽ tưởng là mới giơ
					if (giuKhien(p)) gio.put(p.getUUID(), i - p.getTicksUsingItem());
					else gio.remove(p.getUUID());
				}
			}

			private boolean mo() {
				ServerPlayer m = t.muc;
				if (m == null) return false;
				thay.clear();
				cho.clear();
				Vec3 c = t.boss.position();
				huong = Mau.huong(c, m.position());
				apSat = Math.hypot(m.getX() - c.x, m.getZ() - c.z) > TAM;
				vach = t.vatBao(Ve.dai(t.w, c, Ve.yaw(huong), TAM, 1.2, l.rgb), bao + 2);
				t.vungTay();
				Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_STRONG, 1.6, 0.5);
				for (ServerPlayer p : t.gan) {
					if (!coKhien(p)) Chu.nhanh(p, "Không có khiên thì lùi ra ngoài vòng sáng!", ChatFormatting.YELLOW);
					// người có khiên chỉ nhắc ở nhát đầu, kẻo đè mất lời báo đỡ sớm hay đỡ đúng của nhát trước
					else if (lan == 0) Chu.nhanh(p, "Chuông reo thì giơ khiên!", ChatFormatting.YELLOW);
				}
				return true;
			}

			private void baoTruoc(int u) {
				ServerPlayer m = t.muc;
				// nửa đầu: theo sát người bị nhắm; nửa sau: đứng yên, khoá hướng, để người chơi kịp lùi
				if (dangTheo(u, bao)) {
					for (ServerPlayer p : t.gan) thay.add(p.getUUID());
					if (m != null) {
						Vec3 c = t.boss.position();
						double xa = Math.hypot(m.getX() - c.x, m.getZ() - c.z);
						huong = Mau.huong(c, m.position());
						if (apSat && xa > TOI) t.luot(new Vec3(m.getX(), c.y - 0.2, m.getZ()), Math.clamp(xa / 8, 0.35, 1.0));
					}
				}
				Vec3 c = t.boss.position();
				t.nhinVe(c.add(huong));
				doi(vach, c, 0);
				doi(sang, c, NANG);
				int reo = bao - cua;
				if (u == reo) {
					sang = t.vatBao(Ve.dai(t.w, c.add(0, NANG, 0), Ve.yaw(huong), TAM, 0.5, TRANG), cua + 2);
					Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BELL, 2, 1.6);
					for (ServerPlayer p : t.gan) if (coKhien(p)) p.sendOverlayMessage(Component.literal("Giơ khiên!").withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE));
				} else if (u < reo && u % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.0 * u / bao);
				if (u % 4 == 0) {
					Ve.vong(t.w, Ve.bui(l.rgb, 1.4), c, TAM);
					Vec3 a = t.bung();
					Ve.duong(t.w, Ve.bui(u >= reo ? TRANG : l.rgb, 1.6), a, a.add(huong.scale(TAM)), 0.4);
				}
			}

			private void doi(@Nullable Entity e, Vec3 c, double nang) {
				if (e == null) return;
				e.setPos(c.x, c.y + 0.1 + nang, c.z);
				e.setYRot((float) Mth.wrapDegrees(Ve.yaw(huong) + 180));
			}

			private void chem(int i) {
				Vec3 c = t.boss.position();
				goVach();
				t.vungTay();
				t.tqVung();
				Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.6, 0.6);
				Ve.am(t.w, c, l.he.tieng(), 1.2, 0.8);
				Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, t.bung().add(huong.scale(1.8)), 4, 0.9, 0.2, 0.9, 0);
				Ve.vong(t.w, l.he.hat(), c, TAM - 0.5);
				for (ServerPlayer p : t.gan) {
					if (!thay.contains(p.getUUID()) || !t.trongTran(p)) continue;
					Vec3 d = p.position().subtract(c);
					xuLy(p, xet(trongTam(d.x, d.z, d.y), giuKhien(p), p.isBlocking(), daGio(p, i), cua), i);
				}
			}

			/** Người đang chờ khiên: khiên đã ăn đòn thì đỡ sạch, bỏ khiên hoặc hết hạn thì trúng. */
			private void xetCho(boolean het, int i) {
				for (ServerPlayer p : t.gan) {
					if (!cho.contains(p.getUUID())) continue;
					Ket k = chot(giuKhien(p), p.isBlocking(), daGio(p, dau + bao), cua, het);
					if (k != Ket.CHO_KHIEN) cho.remove(p.getUUID());
					xuLy(p, k, i);
				}
				if (het) cho.clear(); // người đã rời sân hay gục trong lúc chờ
			}

			/** Số tick đã giơ khiên tính tới nhịp chém; âm là giơ sau nhịp. */
			private int daGio(ServerPlayer p, int nhip) {
				Integer tu = gio.get(p.getUUID());
				return tu == null ? -1 : nhip - tu;
			}

			private void xuLy(ServerPlayer p, Ket k, int i) {
				switch (k) {
					case CHO_KHIEN -> cho.add(p.getUUID());
					case TRUNG -> {
						l.trung(t, p);
						Chu.nhanh(p, coKhien(p) ? "Khiên chưa kịp đỡ, chuông reo là giơ ngay!" : "Trúng chém! Không khiên thì phải ra ngoài vòng sáng.", ChatFormatting.RED);
					}
					case SACH -> {
						t.tqCham(p);
						baoDo(t, p);
						khungHet = i + KHUNG;
						Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 2, 1.0);
						if (t.boss != null) { // đòn lên người trước đó có thể dội gai và hạ boss ngay trong nhát này
							Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 0.8, 1.7);
							Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 20, 0.6, 0.4);
						}
						p.sendOverlayMessage(Component.literal("Đỡ đúng lúc!").withStyle(ChatFormatting.GREEN));
					}
					case MUON -> {
						t.tqCham(p);
						p.stopUsingItem(); // gạt khiên xuống, không thì khiên nuốt trọn nửa đòn còn lại
						Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 1.5, 0.6);
						l.trung(t, p, 0.5);
						p.sendOverlayMessage(Component.literal("Giơ khiên sớm quá, đòn vẫn lọt một nửa!").withStyle(ChatFormatting.RED));
					}
					case HUT -> {}
				}
			}

			private void goVach() {
				if (vach != null) t.boVat(vach);
				if (sang != null) t.boVat(sang);
				vach = sang = null;
			}

			@Override
			public void dut() {
				goVach();
				cho.clear();
				gio.clear();
			}
		};
	}

	/** Đỡ sạch thì không có sát thương nên sổ đỡ đòn của trận và vai Hiệp Sĩ không tự thấy: phải báo cho cả hai. */
	static void baoDo(Tran t, ServerPlayer p) {
		DlNghe.viec(t, "do_khien", p);
		dq2vai.VaiHiepSi.doSach(p);
	}

	private static boolean giuKhien(ServerPlayer p) {
		return p.isUsingItem() && p.getUseItem().has(DataComponents.BLOCKS_ATTACKS);
	}

	private static boolean coKhien(ServerPlayer p) {
		return p.getMainHandItem().has(DataComponents.BLOCKS_ATTACKS) || p.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
	}

	/** dx, dz, dy: vị trí người chơi so với chân boss. */
	static boolean trongTam(double dx, double dz, double dy) {
		return Math.hypot(dx, dz) <= TAM && dy > -2.5 && dy < 3.6;
	}

	/** Boss còn theo người bị nhắm ở tick u của phần báo (nửa đầu). */
	static boolean dangTheo(int u, int bao) {
		return u < bao / 2;
	}

	/** daGio: số tick đã giơ khiên tính tới nhịp chém (âm là giơ sau nhịp); cua: giơ trong chừng ấy tick là đúng lúc. */
	static Ket xet(boolean trongTam, boolean giuKhien, boolean chan, int daGio, int cua) {
		if (!trongTam) return Ket.HUT;
		if (!giuKhien || daGio < 0) return Ket.TRUNG;
		if (daGio > cua) return chan ? Ket.MUON : Ket.TRUNG;
		return chan ? Ket.SACH : Ket.CHO_KHIEN;
	}

	/** Người đang chờ khiên (đã trong tầm lúc chém): het là hết hạn chờ, khiên vẫn chưa ăn đòn thì trúng. */
	static Ket chot(boolean giuKhien, boolean chan, int daGio, int cua, boolean het) {
		Ket k = xet(true, giuKhien, chan, daGio, cua);
		return het && k == Ket.CHO_KHIEN ? Ket.TRUNG : k;
	}
}
