package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqquai.XepHang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Thay da: một phần nhỏ quái sinh tự nhiên thành loài 2.0 cùng thân, hợp vùng và hợp giờ. Không thêm quái mới, chỉ đổi con vừa sinh,
 * và làm trước khi quay hạng cũ (XepHang.truocHang) nên con thay da vẫn được quay hạng như thường.
 * Quái địch thành loài thù địch, tinh anh, hoặc loài trung lập cùng thân; thú và quái trung tính thành loài hiền hoặc trung lập. Trong Miền Thắp Đêm
 * thú còn có thể thành loài thù địch; ba chiều gốc thì không bao giờ, để trại thú của người chơi yên.
 */
public final class SinhQuai implements Goi2 {
	static final String CHIEU_MIEN = "thapdem:mien";
	/** Trần thay da của một con quái địch ở ba chiều gốc. */
	static final double TRAN_GOC = 0.30;
	static final double TI_LE_MIEN = 0.70;
	static final double TI_LE_LANH = 0.04;
	/** Riêng trong Miền Thắp Đêm: phần thú (sói, ếch, ong...) thành loài thù địch cùng thân. */
	static final double TI_LE_MIEN_THU = 0.35;
	/** Thân quái địch mà loài trung lập có mặc: con vừa sinh chỉ xét bảng dich, nên loài ấy phải nằm ở đó mới ra được. */
	static final Set<String> THAN_DICH = Set.of("skeleton", "silverfish", "enderman", "zombified_piglin");

	/** Một loài trong bảng tra: trọng số theo độ hiếm (cũng là số phần trăm góp vào xác suất), giờ xuất hiện, máu tối đa. */
	record Muc(String ma, int nang, String gio, double mau) {}

	/** Hoàn cảnh của con vừa sinh. mauSan: chỉ nhận loài có máu từ số này trở lên. */
	record Canh(boolean mien, boolean coNgayDem, boolean dem, double mauSan) {}

	/** Khoá là khoa(vùng, thân). dich: loài đánh người, cùng loài trung lập trên thân quái địch. lanh: loài hiền và trung lập còn lại. */
	record Bang(Map<String, List<Muc>> dich, Map<String, List<Muc>> lanh) {
		List<Muc> tra(boolean laDich, String vung, String than) {
			return (laDich ? dich : lanh).getOrDefault(khoa(vung, than), List.of());
		}
	}

	private static Bang bang = new Bang(Map.of(), Map.of());

	@Override
	public void dangKy() {
		bang = dung(Kho2.tatCa("quai"));
		XepHang.truocHang = SinhQuai::thayDa;
	}

	// ---------- Phần thuần ----------
	static String khoa(String vung, String than) {
		return vung + "|" + than;
	}

	static int nang(String doHiem) {
		return switch (doHiem) {
			case "thuong" -> 8;
			case "it" -> 3;
			case "hiem" -> 2;
			default -> 0;
		};
	}

	/** Dựng bảng tra từ dq2/quai. Tệp thiếu trường hay sai kiểu thì bỏ riêng loài ấy. */
	static Bang dung(Map<String, JsonObject> quai) {
		Map<String, List<Muc>> dich = new HashMap<>(), lanh = new HashMap<>();
		quai.forEach((ma, o) -> {
			try {
				String vung = Json2.chu(o, "vung", ""), than = Json2.chu(o, "than", "");
				int nang = nang(Json2.chu(o, "do_hiem", ""));
				Map<String, List<Muc>> vao = switch (Json2.chu(o, "loai", "")) {
					case "thu_dich", "tinh_anh" -> dich;
					case "trung_lap" -> THAN_DICH.contains(than) ? dich : lanh;
					case "hien" -> lanh;
					default -> null;
				};
				if (vao == null || nang == 0 || vung.isEmpty() || than.isEmpty()) return;
				double mau = Json2.so(o.getAsJsonObject("chi_so"), "mau", 20);
				vao.computeIfAbsent(khoa(vung, than), k -> new ArrayList<>()).add(new Muc(ma, nang, Json2.chu(o, "gio", "moi"), mau));
			} catch (RuntimeException e) {
				Khoi2.LOG.warn("[2.0] bang thay da bo qua {}: {}", ma, e.toString());
			}
		});
		return new Bang(dong(dich), dong(lanh));
	}

	private static Map<String, List<Muc>> dong(Map<String, List<Muc>> m) {
		m.replaceAll((k, v) -> List.copyOf(v));
		return Map.copyOf(m);
	}

	/** Con lồng, boss, raid, máy và con đã là quái 2.0 thì để nguyên. */
	static boolean boQua(Iterable<String> the) {
		for (String t : the) {
			if (t.equals("quantri.spawner") || t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dqmay") || t.startsWith("dq2")) return true;
		}
		return false;
	}

	/** Chiều không có ngày đêm (Nether, The End) thì giờ nào cũng hợp. */
	static boolean hopGio(String gio, boolean coNgayDem, boolean dem) {
		if (!coNgayDem) return true;
		return switch (gio) {
			case "dem" -> dem;
			case "ngay" -> !dem;
			default -> true;
		};
	}

	private static boolean hop(Muc m, Canh c) {
		return hopGio(m.gio(), c.coNgayDem(), c.dem()) && m.mau() >= c.mauSan();
	}

	/** Xác suất đổi một con khi các loài hợp cảnh có tổng trọng số là tong. */
	static double tiLe(boolean laDich, boolean mien, int tong) {
		if (tong <= 0) return 0;
		if (!laDich) return TI_LE_LANH;
		return mien ? TI_LE_MIEN : Math.min(tong / 100.0, TRAN_GOC);
	}

	/** Loài cho một con vừa sinh, hoặc null khi con ấy giữ nguyên. x là số ngẫu nhiên trong [0; 1). */
	static @Nullable String chon(List<Muc> ds, boolean laDich, Canh c, double x) {
		int tong = 0;
		for (Muc m : ds) if (hop(m, c)) tong += m.nang();
		double t = tiLe(laDich, c.mien(), tong);
		// x đã dưới ngưỡng thì x / t lại rải đều trong [0; 1): dùng luôn để bốc loài theo trọng số
		return x < t ? boc(ds, c, x / t) : null;
	}

	/** Bốc theo trọng số trong các loài hợp cảnh; x rải đều trong [0; 1). null khi không loài nào hợp. */
	private static @Nullable String boc(List<Muc> ds, Canh c, double x) {
		double y = 0;
		for (Muc m : ds) if (hop(m, c)) y += m.nang();
		y *= x;
		String cuoi = null;
		for (Muc m : ds) {
			if (!hop(m, c)) continue;
			cuoi = m.ma();
			y -= m.nang();
			if (y < 0) break;
		}
		return cuoi;
	}

	/**
	 * Loài cho một con theo thân. Quái địch xét bảng thù địch; chỉ khi bảng ấy không có loài nào hợp cảnh thì con trung tính mới xét bảng lành,
	 * để hai lượt không cộng lại vượt trần. Thú trong Miền Thắp Đêm cũng xét bảng thù địch trước với tỉ lệ TI_LE_MIEN_THU, trượt thì xét bảng lành.
	 */
	static @Nullable String chonCho(Bang b, String vung, String than, boolean dich, boolean trungTinh, Canh c, double x) {
		if (dich) {
			List<Muc> ds = b.tra(true, vung, than);
			for (Muc m : ds) if (hop(m, c)) return chon(ds, true, c, x);
			if (!trungTinh) return null;
		} else if (c.mien()) {
			String ma = boc(b.tra(true, vung, than), c, Math.min(1, x / TI_LE_MIEN_THU));
			if (ma != null) {
				if (x < TI_LE_MIEN_THU) return ma;
				x = (x - TI_LE_MIEN_THU) / (1 - TI_LE_MIEN_THU); // phần còn lại rải đều lại, để bảng lành giữ nguyên tỉ lệ của nó
			}
		}
		return chon(b.tra(false, vung, than), false, c, x);
	}

	/** Trận khu cũng quay hạng cho lính của nó qua XepHang.sinhTuNhien: nhìn chuỗi lớp đang gọi để không thay da lính ấy. */
	static boolean linhTran(Stream<String> lopGoi) {
		return lopGoi.anyMatch(t -> t.startsWith("dqkhu."));
	}

	// ---------- Phần đụng game ----------
	/** Gọi cho mọi con sinh tự nhiên, ngay trước khi vào thế giới. Lỗi không được lọt ra ngoài bộ sinh quái. */
	private static void thayDa(Mob m) {
		try {
			thu(m);
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] loi khi thay da quai", e);
		}
	}

	/** Con non thì để yên: thân nhỏ, chạy nhanh mà mang chỉ số của loài thù địch hay tinh anh thì đánh không kịp. */
	private static void thu(Mob m) {
		if (!Bat.co("nd.quai") || !(m.level() instanceof ServerLevel w) || m.isBaby() || m.hasCustomName() || SoQuai.coChu(m) || boQua(m.entityTags())) return;
		Identifier than = BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
		if (!than.getNamespace().equals("minecraft")) return;
		// đồ của loài sẽ đè mất cờ đội trưởng tuần tra (nguồn bình điềm) và đinh ba của xác đuối
		if (m instanceof PatrollingMonster x && x.isPatrolLeader() || m.getMainHandItem().is(Items.TRIDENT)) return;
		BlockPos o = m.blockPosition();
		String vung = Vung.cua(w, o);
		// chỗ không thấy trời là nơi người ta làm farm: ở đó con thay da không được ít máu hơn thân gốc, cũng không to hơn (như hạng quái cũ)
		boolean thayTroi = w.canSeeSky(BlockPos.containing(m.getX(), m.getEyeY(), m.getZ()));
		double san = thayTroi ? 0 : m.getAttributeBaseValue(Attributes.MAX_HEALTH);
		// Yên bình: game không tự xoá thú, nên không biến chúng thành loài thù địch
		boolean mien = w.dimension().identifier().toString().equals(CHIEU_MIEN) && (m instanceof Enemy || w.getDifficulty() != Difficulty.PEACEFUL);
		Canh c = new Canh(mien, !w.dimensionType().hasFixedTime(), w.isDarkOutside(), san);
		String ma = chonCho(bang, vung, than.getPath(), m instanceof Enemy, m instanceof NeutralMob, c, m.getRandom().nextDouble());
		// hỏi chuỗi gọi sau cùng vì chỉ cần khi đã bốc trúng
		if (ma == null || StackWalker.getInstance().walk(f -> linhTran(f.limit(40).map(StackWalker.StackFrame::getClassName)))) return;
		SoQuai.Loai l = SoQuai.loai(ma);
		if (l == null || !GoiQuai2.raDuoc(w.getDifficulty(), l)) return;
		// loài to hơn thân gốc mà chỗ sinh chật thì thôi, kẻo con quái ngạt trong tường
		double phong = GoiQuai2.phong(m, l) / (thayTroi ? 1 : Math.max(1, l.co()));
		if (phong > 1 && !w.noCollision(GoiQuai2.hop(m, l, m.getX(), m.getY(), m.getZ()))) return;
		if (!SoQuai.mac(m, ma, null) || thayTroi || l.co() <= 1) return;
		// gỡ phần phóng to mà mac vừa đặt
		AttributeInstance co = m.getAttribute(Attributes.SCALE);
		if (co != null) co.removeModifier(Identifier.fromNamespaceAndPath("dq2", "co"));
	}
}
