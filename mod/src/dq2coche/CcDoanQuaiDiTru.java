package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;

/** Đoàn quái di trú: báo trước đường đi, rồi một đàn nhện kèm hai phù thuỷ đi ngang gần một người chơi. Chặn đánh thì được nguyên liệu, né thì thôi. */
public final class CcDoanQuaiDiTru implements CoChe {
	/** Mặt đất trên đường đoàn đi lệch độ cao lúc báo tối đa chừng này khối. */
	private static final int LECH = 32;
	private final List<Mob> doan = new ArrayList<>();
	private final UUID suat = UUID.randomUUID();
	private DuongDiTru duong; // null khi không có đoàn
	private boolean dangDi;
	private int dem, cao; // dem: tick của chặng hiện tại, lúc chưa có đoàn chỉ chạy khi có người; cao: độ cao người làm mốc

	@Override
	public void mo(KhungCoChe k) {
		k.dongServer(this::don);
		k.moiNhip(40, s -> nhip(k, s.overworld()));
		k.haQuai((p, e, nguon) -> ThuongDiTru.ha(k, p, e));
		k.trang("minecraft:compass", (p, man) -> {
			double conPhut = k.so("cach_phut", 30) - dem / 1200.0;
			if (duong == null) man.them(Khoi.dong(conPhut > 0 ? "Chưa có đoàn nào. Chơi thêm khoảng " + (long) Math.ceil(conPhut) + " phút nữa sẽ có tin."
				: "Đoàn đang đợi có người đứng ngoài trời ở Thế giới thường rồi mới lên đường."));
			else {
				man.them(Khoi.dong((dangDi ? "Đoàn đang đi, còn " + doan.size() + " con" : "Đoàn sắp lên đường") + ", nhắm hướng " + duong.huong() + "."));
				String xa = p.level().dimension() == Level.OVERWORLD ? ", cách bạn " + (int) duong.cach(p.getX(), p.getZ()) + " khối." : ", ở Thế giới thường.";
				man.them(Khoi.muc("Từ " + duong.dau() + " tới " + duong.cuoi() + xa).mon("minecraft:spyglass"));
			}
			man.them(Khoi.dong("Nhện ngoài nắng chỉ đánh trả, trong tối thì tự lao vào; phù thuỷ lúc nào cũng dữ."));
			man.them(Khoi.dong("Mỗi con bạn hạ cho " + k.nguyen("tro_moi_con", 3) + " " + NguyenLieu.ten("tro_canh") + ". Hạ con dẫn đoàn thì ai đứng trong 16 khối được " + k.nguyen("an_con_dau", 4) + " " + NguyenLieu.ten("dong_an") + ". Mỗi giờ chơi nhận tối đa " + k.nguyen("tran_tro", 60) + " " + NguyenLieu.ten("tro_canh") + " và " + k.nguyen("tran_an", 8) + " " + NguyenLieu.ten("dong_an") + "."));
		}, (p, nut) -> {});
	}

	private void nhip(KhungCoChe k, ServerLevel w) {
		if (duong == null && w.players().isEmpty()) return;
		dem += 40;
		if (dangDi) di(k, w);
		else if (duong != null) {
			if (dem >= k.so("bao_truoc_giay", 90) * 20) len(k, w);
		} else if (dem >= k.so("cach_phut", 30) * 1200) bao(k, w);
	}

	private void bao(KhungCoChe k, ServerLevel w) {
		List<ServerPlayer> ngoai = w.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p) && w.canSeeSky(p.blockPosition()) && !CcKheNutBongToi.coTran.test(w, p.blockPosition())).toList();
		if (ngoai.isEmpty() || w.getDifficulty() == Difficulty.PEACEFUL || !w.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		ServerPlayer neo = ngoai.get(w.getRandom().nextInt(ngoai.size()));
		dem = 0;
		duong = DuongDiTru.qua(neo.getX(), neo.getZ(), w.getRandom().nextInt(8), k.so("ben", 24), k.so("nua", 48));
		cao = neo.getBlockY();
		loa(w, "Đoàn quái di trú sắp đi từ " + duong.dau() + " sang hướng " + duong.huong() + ", ngang gần " + neo.getPlainTextName() + ". Còn " + k.nguyen("bao_truoc_giay", 90) + " giây để ra chặn hoặc tránh đường.");
	}

	private void len(KhungCoChe k, ServerLevel w) {
		double[] giua = duong.moc(duong.dai() / 2);
		// trận mở trong lúc báo trước: đoàn rẽ đi, không kéo quái qua sân
		boolean re = w.getDifficulty() == Difficulty.PEACEFUL || CcKheNutBongToi.coTran.test(w, BlockPos.containing(giua[0], cao, giua[1]));
		int n = re ? 0 : Math.min(k.nguyen("so_con", 10), SuatQuai.con(suat));
		for (int i = 0; i < n; i++) {
			Mob m = CcQuaiTheoGioVaTrang.tha(w, i >= n - 2 ? EntityTypes.WITCH : EntityTypes.SPIDER, duong.x0() + i % 4 * 2 - 3, duong.z0() + i / 4 * 2 - 2, cao, LECH, false);
			if (m == null) continue;
			if (doan.isEmpty()) {
				m.setCustomName(Component.literal("Con Dẫn Đoàn"));
				m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(k.so("mau_con_dau", 60));
				m.getAttribute(Attributes.SCALE).setBaseValue(1.5);
				m.refreshDimensions();
				if (!w.noCollision(m)) m.getAttribute(Attributes.SCALE).setBaseValue(1); // chỗ chật thì giữ cỡ thường, khỏi ngạt trong tường
				m.setHealth(m.getMaxHealth());
				m.addTag("dq2.doan.dau");
			}
			m.addTag("dq2.doan");
			SuatQuai.nhan(suat, m);
			doan.add(m);
		}
		dem = 0;
		dangDi = !doan.isEmpty();
		if (dangDi) loa(w, "Đoàn quái di trú đã lên đường từ " + duong.dau() + ".");
		else xong(w, "Đoàn quái di trú đã rẽ đi lối khác.");
	}

	private void di(KhungCoChe k, ServerLevel w) {
		doan.removeIf(m -> m.isRemoved() || !m.isAlive());
		double tien = dem * k.so("buoc", 0.07);
		if (doan.isEmpty() || tien > duong.dai() + 16) {
			doan.stream().filter(m -> m.getTarget() == null).forEach(Mob::discard);
			xong(w, doan.isEmpty() ? "Đoàn quái di trú không còn con nào trên đường." : "Đoàn quái di trú đã đi khỏi.");
			return;
		}
		double[] d = duong.moc(tien);
		BlockPos moc = BlockPos.containing(d[0], cao, d[1]);
		int y = w.isLoaded(moc) ? w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, moc).getY() : cao;
		if (Math.abs(y - cao) > LECH) y = cao; // cột này có công trình bắc cao trên đầu hoặc là vực: đoàn đi tiếp ngang tầm đất đã chọn lúc báo
		for (Mob m : doan) {
			m.setNoActionTime(0); // đang hành quân thì game không tự dọn
			if (m.getTarget() == null) m.getNavigation().moveTo(d[0], y, d[1], 1.0);
		}
	}

	private static void loa(ServerLevel w, String chu) { for (ServerPlayer p : w.players()) Chu.chat(p, chu, ChatFormatting.GOLD); }
	private void xong(ServerLevel w, String chu) { loa(w, chu); don(); }
	private void don() { doan.clear(); duong = null; dangDi = false; dem = 0; }
}

/** Phần thưởng khi chặn đoàn. */
final class ThuongDiTru {
	/** Người ra đòn cuối luôn được; người đứng cạnh phải còn đứng (không gục, không chỉ xem) và trong 16 khối. */
	public static boolean duocNhan(boolean haTay, boolean conDung, double binhPhuongXa) {
		return haTay || conDung && binhPhuongXa <= 256;
	}

	/** Người hạ được tro mỗi con; con dẫn đoàn ngã thì ai đứng trong 16 khối cũng có Đồng Ấn. Cả hai có trần mỗi giờ chơi. */
	static void ha(KhungCoChe k, ServerPlayer p, LivingEntity e) {
		if (!e.entityTags().contains("dq2.doan")) return;
		if (!e.entityTags().contains("dq2.doan.dau")) {
			int so = k.tranGio(p, "tro", k.nguyen("tro_moi_con", 3), k.nguyen("tran_tro", 60));
			if (so > 0) k.nhanh(p, "Chặn đoàn di trú: +" + NguyenLieu.roi(p, "tro_canh", so) + " " + NguyenLieu.ten("tro_canh"), ChatFormatting.AQUA);
		} else for (ServerPlayer q : ((ServerLevel) e.level()).players()) {
			if (!duocNhan(q == p, q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q), q.distanceToSqr(e))) continue;
			int so = k.tranGio(q, "dau", k.nguyen("an_con_dau", 4), k.nguyen("tran_an", 8));
			if (so > 0) Chu.chat(q, "Con dẫn đoàn đã ngã: +" + NguyenLieu.roi(q, "dong_an", so) + " " + NguyenLieu.ten("dong_an"), ChatFormatting.AQUA);
		}
	}
}

/** Đoạn đường thẳng của đoàn: từ (x0, z0) tới (x1, z1). */
record DuongDiTru(double x0, double z0, double x1, double z1, String huong) {
	private static final String[] HUONG = {"Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc", "Bắc", "Đông Bắc"};

	/** Đường dài 2 x nua theo hướng h (0 là Đông, mỗi nấc 45 độ), lọt ngang cách điểm (px, pz) đúng ben khối. */
	public static DuongDiTru qua(double px, double pz, int h, double ben, double nua) {
		double a = h * Math.PI / 4, dx = Math.cos(a), dz = Math.sin(a), cx = px - dz * ben, cz = pz + dx * ben;
		return new DuongDiTru(cx - dx * nua, cz - dz * nua, cx + dx * nua, cz + dz * nua, HUONG[Math.floorMod(h, 8)]);
	}

	public double dai() { return Math.hypot(x1 - x0, z1 - z0); }

	/** Điểm cách đầu đường tien khối, không vượt ra ngoài hai đầu. */
	public double[] moc(double tien) {
		double t = Math.max(0, Math.min(1, tien / dai()));
		return new double[] {x0 + (x1 - x0) * t, z0 + (z1 - z0) * t};
	}

	/** Khoảng cách ngắn nhất từ (px, pz) tới đoạn đường. */
	public double cach(double px, double pz) {
		double[] m = moc(((px - x0) * (x1 - x0) + (pz - z0) * (z1 - z0)) / dai());
		return Math.hypot(px - m[0], pz - m[1]);
	}

	public String dau() { return "(" + Math.round(x0) + ", " + Math.round(z0) + ")"; }
	public String cuoi() { return "(" + Math.round(x1) + ", " + Math.round(z1) + ")"; }
}
