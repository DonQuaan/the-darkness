package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Chỗ hiểm, hai biến thể theo chẵn lẻ của khoá: giữ vòng sáng 90 giây, hoặc lấy ấn ở mốc trong cùng rồi ra cửa trong 60 giây
 * (nơi đường ra dài thì tệp công trình có "giay_thoat", lam.py tính theo đường đi bộ thật của khuôn).
 * Thời gian đếm bằng số lần gọi nhip (10 tick một lần).
 */
public final class ViecHiem implements KieuViec {
	static final int NHIP_GIU = 180, NHIP_THOAT = 120, NHIP_DOT = 30;
	static final double BAN_KINH = 4, GAN_CUA = 3.5;
	/** Số nhịp đã giữ của từng công trình, để mọi người bỏ ra ngoài rồi quay lại không phải làm từ đầu. */
	static final Map<String, Integer> DA_GIU = new HashMap<>();

	static boolean bienTheThoat(String khoa) {
		return Math.floorMod(khoa.hashCode(), 2) == 1;
	}

	/** Đứng trong vòng thì đếm thêm, ra ngoài thì đứng số. */
	static int giu(int da, boolean trongVong) {
		return trongVong ? Math.min(NHIP_GIU, da + 1) : da;
	}

	/** Số nhịp được chạy của công trình này; tệp không khai thì 60 giây. */
	static int nhipThoat(JsonObject o) {
		return 2 * Math.clamp(Json2.nguyen(o, "giay_thoat", NHIP_THOAT / 2), 30, 300);
	}

	static int giay(int nhip) {
		return (nhip + 1) / 2;
	}

	static boolean trongVong(double dx, double dy, double dz) {
		return dx * dx + dz * dz <= BAN_KINH * BAN_KINH && Math.abs(dy) <= 3;
	}

	/** Điểm trong cùng: xa cửa gần nhất của nó nhất; không có cửa thì điểm gần tâm nhất. */
	static int trongCung(List<Vec3> ung, List<Vec3> cua, Vec3 tam) {
		int chon = 0;
		double tot = -Double.MAX_VALUE;
		for (int i = 0; i < ung.size(); i++) {
			Vec3 v = ung.get(i);
			double d = cua.isEmpty() ? -v.distanceToSqr(tam) : cua.stream().mapToDouble(v::distanceToSqr).min().getAsDouble();
			if (d > tot) {
				tot = d;
				chon = i;
			}
		}
		return chon;
	}

	/** Chỗ đặt được ấn: bệ, và nóc rương (mốc rương là chính ô rương, đặt ngay đó thì ấn nằm lọt trong rương, không thấy). */
	static List<Vec3> choAn(List<Vec3> be, List<Vec3> ruong, Vec3 tam) {
		List<Vec3> ra = new ArrayList<>(be);
		for (Vec3 v : ruong) ra.add(v.add(0, 1, 0));
		if (ra.isEmpty()) ra.add(tam);
		return ra;
	}

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		return bienTheThoat(c.khoa()) ? new Thoat(c) : new Giu(c);
	}

	private static final class Giu implements Phien {
		private final Cho c;
		private final Vec3 tam;
		private final List<Vec3> choQuai;
		private final ViecDiTich.Dan quai;

		Giu(Cho c) {
			this.c = c;
			tam = ViecDiTich.diem(c, 1, 1, "be").getFirst();
			choQuai = new ArrayList<>(c.moc("cua"));
			// quái kéo tới từ ngoài vòng sáng, tám phía, xa nhất 7 ô; phía nào vướng tường, nước, mép đảo thì bỏ
			choQuai.addAll(ViecCT.toa(ViecCT.sanKho(c), tam, 7, 8, (int) BAN_KINH + 1));
			if (choQuai.isEmpty()) choQuai.add(tam);
			quai = new ViecDiTich.Dan(c);
			ViecCT.moc(c, 0, tam, "lantern", "Vòng sáng");
		}

		@Override
		public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
			for (int k = 0; k < 24; k++) {
				double g = Math.PI * 2 * k / 24;
				c.w().sendParticles(ParticleTypes.END_ROD, tam.x + BAN_KINH * Math.cos(g), tam.y + 0.2, tam.z + BAN_KINH * Math.sin(g), 1, 0, 0, 0, 0);
			}
			int o = 0;
			for (ServerPlayer p : trong) if (p.isAlive() && !Guc.dangGuc(p) && trongVong(p.getX() - tam.x, p.getY() - tam.y, p.getZ() - tam.z)) o++;
			int da = DA_GIU.getOrDefault(c.khoa(), 0), moi = giu(da, o > 0);
			if (moi >= NHIP_GIU) {
				DA_GIU.remove(c.khoa());
				ViecDiTich.keu(c, tam, SoundEvents.BELL_BLOCK, 1.0F);
				return KetQua.XONG;
			}
			DA_GIU.put(c.khoa(), moi);
			String chu = o > 0 ? "Giữ vòng sáng: còn " + giay(NHIP_GIU - moi) + " giây"
				: moi == 0 ? "Bước vào vòng sáng để bắt đầu giữ" : "Vào lại vòng sáng, đã giữ " + moi / 2 + "/" + NHIP_GIU / 2 + " giây";
			if (moi != da && moi % NHIP_DOT >= NHIP_DOT - 4 && NHIP_GIU - moi > 4) {
				chu = "Quái sắp kéo tới. " + chu;
				if (moi % NHIP_DOT == NHIP_DOT - 4) ViecDiTich.keu(c, tam, SoundEvents.BELL_BLOCK, 0.6F);
			}
			for (ServerPlayer p : trong) Chu.nhanh(p, chu, o > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY);
			if (moi != da && moi % NHIP_DOT == 0) quai.tha(choQuai, Math.min(4, 1 + o));
			return KetQua.DANG;
		}

		@Override
		public String nhac() {
			return "Đứng trong vòng sáng cho đủ " + NHIP_GIU / 2 + " giây. Bước ra thì đồng hồ dừng, không mất phần đã giữ.";
		}

		@Override
		public void don() {
			ViecCT.goMoc(c);
			quai.don();
		}
	}

	private static final class Thoat implements Phien {
		private final Cho c;
		private final Vec3 an;
		private final List<Vec3> cua;
		private final ViecDiTich.Dan quai;
		private final int han;
		private UUID cam;
		private int con;

		Thoat(Cho c) {
			this.c = c;
			han = nhipThoat(c.o());
			cua = c.moc("cua");
			List<Vec3> ung = choAn(c.moc("be"), c.moc("ruong"), ViecCT.tam(c));
			an = ung.get(trongCung(ung, cua, ViecCT.tam(c)));
			quai = new ViecDiTich.Dan(c);
			dung(true);
		}

		private void dung(boolean coAn) {
			ViecCT.goMoc(c);
			if (coAn) ViecCT.moc(c, 0, an, "gold_block", "Ấn cũ");
			for (int i = 0; i < cua.size(); i++) ViecCT.moc(c, i + 1, cua.get(i), "lantern", "Lối ra");
		}

		@Override
		public void bam(ServerPlayer p, int i) {
			if (i != 0 || cam != null || Guc.dangGuc(p)) return;
			cam = p.getUUID();
			con = han;
			dung(false);
			ViecDiTich.keu(c, an, SoundEvents.BELL_BLOCK, 0.6F);
			List<Vec3> cho = cua.isEmpty() ? ViecCT.toa(ViecCT.sanKho(c), an, 5, 8, 2) : cua;
			int ra = quai.tha(cho.isEmpty() ? List.of(an) : cho, 3);
			String coi = ra > 0 ? " Coi chừng quái chặn lối." : "";
			for (ServerPlayer q : c.w().players()) if (q != p && c.hop().isInside(q.blockPosition())) Chu.chat(q, "Đồng đội đã cầm được ấn, mở đường cho họ ra cửa." + coi, ChatFormatting.GOLD);
			Chu.chat(p, "Bạn cầm được ấn. Chạy ra cửa trong " + han / 2 + " giây!" + coi, ChatFormatting.GOLD);
		}

		/** Đã ra tới cửa hoặc ra hẳn ngoài công trình; khuôn không ghi cửa thì tới sát mép là được. */
		private boolean daRa(ServerPlayer p) {
			BoundingBox h = c.hop();
			var b = p.blockPosition();
			// chỉ tính ra ngoài theo bề ngang: trèo vượt nóc hay đào xuống dưới không phải là ra cửa
			if (b.getX() < h.minX() || b.getX() > h.maxX() || b.getZ() < h.minZ() || b.getZ() > h.maxZ()) return true;
			Vec3 o = p.position();
			for (Vec3 v : cua) if (o.distanceToSqr(v) <= GAN_CUA * GAN_CUA) return true;
			return cua.isEmpty() && o.distanceToSqr(an) >= 36
				&& (o.x - h.minX() <= 2 || h.maxX() + 1 - o.x <= 2 || o.z - h.minZ() <= 2 || h.maxZ() + 1 - o.z <= 2);
		}

		@Override
		public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
			if (cam == null) return KetQua.DANG;
			ServerPlayer p = c.w().getServer().getPlayerList().getPlayer(cam);
			// đi quá xa (dịch chuyển về nhà, đổi chiều) thì không tính là chạy thoát
			if (p == null || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p) || p.level() != c.w() || !c.hop().inflatedBy(8).isInside(p.blockPosition())) return roi(p, "Ấn đã về chỗ cũ.");
			if (daRa(p)) {
				// ViecCT thưởng theo danh sách này: người mang ấn đã ra khỏi hộp mà đồng đội còn ở trong thì phải thêm vào, không thì mất phần
				if (!trong.isEmpty() && !trong.contains(p)) trong.add(p);
				return KetQua.XONG;
			}
			if (--con <= 0) return roi(p, "Hết giờ, ấn đã về chỗ cũ. Vào lấy lại được ngay.");
			Chu.nhanh(p, "Chạy ra cửa: còn " + giay(con) + " giây", con <= 20 ? ChatFormatting.RED : ChatFormatting.AQUA);
			return KetQua.DANG;
		}

		private KetQua roi(ServerPlayer p, String chu) {
			cam = null;
			dung(true);
			quai.don();
			if (p != null) Chu.chat(p, chu, ChatFormatting.YELLOW);
			return KetQua.DANG;
		}

		@Override
		public String nhac() {
			return "Lấy ấn ở chỗ sâu nhất rồi mang ra cửa trong " + han / 2 + " giây. Nhớ đường trước khi chạm vào ấn.";
		}

		@Override
		public void don() {
			cam = null;
			ViecCT.goMoc(c);
			quai.don();
		}
	}
}
