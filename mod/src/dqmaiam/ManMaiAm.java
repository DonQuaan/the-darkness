package dqmaiam;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.KinhNghiem;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

/** Ba màn "maiam", "maiamdo", "maiamso", lệnh /maiam, chuột phải vào bếp và điều kiện của nút ở phím G. */
final class ManMaiAm {
	private static final int TEN_TOI_DA = 24;
	private static final int GAN_GIUONG = 32;
	private static final int CHUYEN_HIEN = 15, NGUOI_HIEN = 12, NHAN_HIEN = 20, LOAI_HIEN = 4;
	private static final Map<String, String> TEN_NHOM = Map.ofEntries(Map.entry("giuong", "Giường"), Map.entry("ghe", "Ghế"), Map.entry("ban", "Bàn"),
		Map.entry("den", "Đèn"), Map.entry("tham", "Thảm"), Map.entry("cay", "Cây"), Map.entry("sach", "Kệ sách"), Map.entry("bep", "Bếp"), Map.entry("nhac", "Nhạc cụ"),
		Map.entry("rem", "Rèm"), Map.entry("tranh", "Tranh ảnh"), Map.entry("tuong", "Tượng"), Map.entry("be", "Bể nước"), Map.entry("trung", "Đồ trưng"));

	/** Cho bài thử: màn dựng gần nhất, số lần dựng và lời nói gần nhất. */
	static String jsonCuoi = "";
	static int lanMan;
	static String loiCuoi = "";

	private ManMaiAm() {}

	static void dangKy() {
		ManHinh.dangKy("maiam", (p, n) -> bam(p, "maiam", n), p -> ghiLai(man(p, "")));
		ManHinh.dangKy("maiamdo", (p, n) -> bam(p, "maiamdo", n), p -> ghiLai(manDo(p)));
		ManHinh.dangKy("maiamso", (p, n) -> bam(p, "maiamso", n), p -> ghiLai(manSo(p)));
		LenhChoi.dang("maiam", ManMaiAm::lenh, () -> CongTac.bat("maiam"));
		UseBlockCallback.EVENT.register((ai, w, tay, cham) -> {
			if (w.isClientSide() || !(ai instanceof ServerPlayer p) || !CongTac.bat("maiam") || tay != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
				|| p.isSecondaryUseActive() || p.isSpectator() || !laBepLo(p, cham.getBlockPos())) return InteractionResult.PASS;
			ManHinh.mo(p, "maiam");
			return InteractionResult.SUCCESS;
		});
	}

	private static boolean laBepLo(ServerPlayer p, BlockPos cho) {
		return p.level().dimension() == Level.OVERWORLD && SoNha.so.lo.values().stream().anyMatch(l -> l.cho().equals(cho))
			&& p.level().getBlockState(cho).is(BlockTags.CAMPFIRES);
	}

	/** Nút "Mái Ấm" ở phím G: gần lò mình ở, đang trong vùng một nhà, hoặc chưa có nhà mà đang gần giường hồi sinh. */
	static boolean hienNut(ServerPlayer p) {
		if (!CongTac.bat("maiam")) return false;
		if (Bep.trongNha(p) != null) return true;
		if (p.level().dimension() != Level.OVERWORLD) return false;
		SoNha.Lo minh = SoNha.loCua(p.getUUID());
		if (minh != null) return p.distanceToSqr(minh.x + 0.5, minh.y, minh.z + 0.5) <= (double) CauHinh.nutXa * CauHinh.nutXa;
		var cauHinh = p.getRespawnConfig();
		if (cauHinh == null || cauHinh.respawnData().dimension() != Level.OVERWORLD) return false;
		BlockPos c = cauHinh.respawnData().pos();
		if (p.distanceToSqr(c.getX() + 0.5, c.getY(), c.getZ() + 0.5) > (double) GAN_GIUONG * GAN_GIUONG) return false;
		LevelChunk k = p.level().getServer().overworld().getChunkSource().getChunkNow(c.getX() >> 4, c.getZ() >> 4);
		// chunk chưa nạp thì điểm hồi sinh không ép buộc ở Overworld chỉ đến từ giường
		return k != null ? k.getBlockState(c).getBlock() instanceof BedBlock : !cauHinh.forced();
	}

	private static Man ghiLai(Man m) {
		lanMan++;
		jsonCuoi = m.json();
		return m;
	}

	// ---------- Màn chính ----------
	/** xacNhan = "roi" hoặc "doi" khi vừa bấm lần thứ nhất: chỉ màn này mới có nút xác nhận. */
	private static Man man(ServerPlayer p, String xacNhan) {
		Man m = new Man("maiam", "Mái Ấm");
		if (dongLai(m)) return m;
		SoNha.Lo minh = SoNha.loCua(p.getUUID()), gan = Bep.trongNha(p);
		if (minh == null) {
			m.them(Khoi.dong("Đốt một đống lửa trại ở nơi bạn muốn gọi là nhà."));
			m.them(Khoi.dong("Đứng trong " + CauHinh.timBep + " khối quanh bếp rồi bấm nút bên dưới."));
			m.them(Khoi.dong("Ngồi quanh bếp để tích Hơi Ấm, bày đồ đạc để nâng lò."));
			m.nut("nhan", "Nhận bếp này làm lò");
			if (gan != null && !SoNha.cuDan(gan).isEmpty()) m.nut("chung", "Ở chung");
			// đã ngồi nhờ ở một lò còn trong sổ thì có Hơi Ấm và Nếp như bậc 1
			if (SoNha.so.lo.containsKey((int) HoSo.docSo(p, "maiam.nghi"))) {
				thanhHoi(m, p);
				mucNep(m, p);
			}
			return m;
		}
		thanhHoi(m, p);
		m.them(Khoi.dong(dongNha(p, minh)));
		bacKe(m, p, minh);
		mucNep(m, p);
		if (DoNha.dangDo()) m.them(Khoi.dong("Đang có lượt đo nhà, xong sẽ báo ở thanh hành động.").mau("gray"));
		if (p.getUUID().equals(minh.chu)) m.them(Khoi.dong("Đặt tên nhà: /maiam ten <chữ>").mau("gray"));
		m.nut("do", "Đo nhà").nut("tiennghi", "Tiện nghi").nut("so", "Sổ nhà");
		if (gan != null && gan != minh) m.nut("chung", "Ở chung");
		if (p.getUUID().equals(minh.chu)) {
			if (xacNhan.equals("doi")) m.nut("doi:xacnhan", "Bấm lần nữa để dời lò");
			else m.nut("doi", "Dời lò");
		}
		if (xacNhan.equals("roi")) m.nut("roi:xacnhan", "Bấm lần nữa để rời nhà");
		else m.nut("roi", "Rời nhà");
		return m;
	}

	private static void thanhHoi(Man m, ServerPlayer p) {
		int tran = HoiAm.tranGiay(p);
		double co = HoiAm.giay(p);
		m.them(Khoi.thanh("Hơi Ấm " + (long) (co / 60) + "/" + tran / 60 + " phút", co / tran).mau("gold"));
	}

	private static void mucNep(Man m, ServerPlayer p) {
		if (!CongTac.bat("maiam.nep")) {
			m.them(Khoi.dong("Nếp đang tắt.").mau("gray"));
			return;
		}
		Set<Nep.Loai> chon = Nep.chon(p);
		for (Nep.Loai l : Nep.Loai.values()) {
			if (an(p, l)) continue;
			boolean phong = Nep.coPhong(p, l), dang = chon.contains(l);
			m.them(Khoi.muc(l.ten + ": " + l.moTa + (phong ? " Nơi bạn nghỉ có phòng này." : " Nơi bạn nghỉ gần nhất chưa có phòng này.")).mon(l.icon)
				.nut(new Nut("nep:" + l.ma, dang ? "Bỏ" : "Chọn", !dang && !phong)));
		}
	}

	/** Hệ tắt hay sổ hỏng: chỉ một dòng. */
	private static boolean dongLai(Man m) {
		if (!CongTac.bat("maiam")) m.them(Khoi.dong("Mái Ấm đang tắt."));
		else if (SoNha.so.ngung) m.them(Khoi.dong("Sổ Mái Ấm đang hỏng, báo quản trị."));
		else return false;
		return true;
	}

	/** Chơi đơn không có quái hạng nên Kho Chiến Lợi không hiện. */
	private static boolean an(ServerPlayer p, Nep.Loai l) {
		return l == Nep.Loai.KHO && !p.level().getServer().isDedicatedServer();
	}

	private static String dongNha(ServerPlayer p, SoNha.Lo l) {
		List<String> ban = new ArrayList<>();
		for (UUID u : SoNha.cuDan(l)) if (!u.equals(p.getUUID())) ban.add(SoNha.so.o.get(u).ten());
		String cung = ban.isEmpty() ? "chỉ mình bạn" : String.join(", ", ban.subList(0, Math.min(ban.size(), NGUOI_HIEN)))
			+ (ban.size() > NGUOI_HIEN ? " và " + (ban.size() - NGUOI_HIEN) + " người nữa" : "");
		Boolean chay = Bep.chay(l);
		String lua = chay == null ? "Lò ở xa, chưa xem được lửa." : chay ? "Lò đang cháy." : "Lò đang nguội.";
		return l.ten + ". Bậc lò của bạn: " + NangLo.bac(p) + ". Ở cùng: " + cung + ". " + lua;
	}

	private static void bacKe(Man m, ServerPlayer p, SoNha.Lo l) {
		int bac = NangLo.bac(p);
		if (bac >= CauHinh.bac.size()) {
			m.them(Khoi.dong("Lò của bạn đã ở bậc cao nhất."));
			return;
		}
		NangLo.Bac can = NangLo.bang(bac + 1);
		StringBuilder t = new StringBuilder("Lên bậc " + (bac + 1) + ". Tiện nghi " + (l.do_ == null ? "chưa đo" : l.do_.diem) + "/" + can.tienNghi());
		can.nop().forEach((k, v) -> t.append("; ").append(NangLo.ten(k)).append(' ').append(NangLo.dem(p, k)).append('/').append(v));
		if (can.xp() > 0) t.append("; kinh nghiệm ").append(KinhNghiem.co(p)).append('/').append(can.xp());
		t.append('.');
		String loi = NangLo.lyDo(p);
		if (loi != null) t.append(' ').append(loi);
		m.them(Khoi.the(t.toString()).nut(new Nut("nang", "Nâng lò", loi != null)));
	}

	// ---------- Màn tiện nghi ----------
	private static Man manDo(ServerPlayer p) {
		Man m = new Man("maiamdo", "Tiện nghi");
		if (dongLai(m)) return m;
		SoNha.Lo l = nhaDangXem(p);
		if (l == null) return m.them(Khoi.dong("Bạn chưa có nhà.")).nut("maiam", "Quay về");
		SoNha.DoSo d = l.do_;
		m.them(Khoi.dong(d == null ? l.ten + ": chưa đo. Đứng trong vùng nhà rồi bấm Đo nhà." : l.ten + ". Tiện nghi: " + d.diem + " điểm."));
		int toiDa = Math.max(1, Arrays.stream(CauHinh.diemLoai).sum());
		for (String nhom : CauHinh.NHOM) {
			List<String> co = d == null ? List.of() : d.nhom.getOrDefault(nhom, List.of());
			int diem = 0;
			for (int i = 0; i < Math.min(co.size(), CauHinh.diemLoai.length); i++) diem += CauHinh.diemLoai[i];
			StringBuilder t = new StringBuilder(TEN_NHOM.get(nhom) + " " + diem + "/" + toiDa + ".");
			if (!co.isEmpty()) {
				t.append(" Đã có: ").append(String.join(", ", co.stream().limit(LOAI_HIEN).map(ManMaiAm::tenLoai).toList()));
				if (co.size() > LOAI_HIEN) t.append(" và ").append(co.size() - LOAI_HIEN).append(" loại nữa");
				t.append('.');
			}
			String thieu = viDuThieu(nhom, co);
			if (thieu != null) t.append(" Còn thiếu, ví dụ: ").append(thieu).append('.');
			m.them(Khoi.thanh(t.toString(), (double) diem / toiDa));
		}
		for (Nep.Loai loai : Nep.Loai.values()) {
			var ds = CauHinh.phong.get(loai.ma);
			if (ds == null || an(p, loai)) continue;
			boolean du = d != null && d.phong.contains(loai.ma);
			String can = String.join("; ", ds.stream()
				.map(k -> k.so() + (k.theoLoai() ? " loại " : " ") + String.join(" hoặc ", k.muc().stream().map(ManMaiAm::tenMuc).toList())).toList());
			m.them(Khoi.muc(loai.ten + (du ? ": đã đủ." : ": chưa đủ, cần " + can + ".")).mon(loai.icon));
		}
		m.them(Khoi.dong("Lò nằm trong công trình đã khánh thành được thêm " + CauHinh.diemKhanhThanh + " điểm.").mau("gray"));
		return m.nut("do", "Đo nhà").nut("maiam", "Quay về");
	}

	/** Nhà đang đứng trong; không đứng nhà nào thì nhà mình. */
	private static SoNha.Lo nhaDangXem(ServerPlayer p) {
		SoNha.Lo gan = Bep.trongNha(p);
		return gan != null ? gan : SoNha.loCua(p.getUUID());
	}

	private static String viDuThieu(String nhom, List<String> co) {
		for (Map.Entry<Block, String> e : CauHinh.traKhoi.entrySet()) {
			if (e.getValue().equals(nhom) && !co.contains(BuiltInRegistries.BLOCK.getKey(e.getKey()).toString())) return e.getKey().getName().getString();
		}
		for (String id : CauHinh.thucThe.getOrDefault(nhom, List.of())) {
			Identifier ma = Identifier.tryParse(id);
			if (ma != null && BuiltInRegistries.ENTITY_TYPE.containsKey(ma) && co.stream().noneMatch(x -> x.startsWith(id))) return tenLoai(id);
		}
		return null;
	}

	private static String tenLoai(String loai) {
		if (loai.startsWith("minecraft:painting/")) return "tranh " + loai.substring(loai.lastIndexOf(':') + 1);
		if (loai.matches("chair\\d+")) return "ghế ngồi";
		Identifier id = Identifier.tryParse(loai);
		if (id == null) return loai;
		var khoi = BuiltInRegistries.BLOCK.getOptional(id);
		if (khoi.isPresent()) return khoi.get().getName().getString();
		return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(x -> x.getDescription().getString()).orElse(id.getPath());
	}

	/** Một mục điều kiện phòng: "@chua", "@nhóm", "#thẻ" hoặc id. */
	private static String tenMuc(String muc) {
		if (muc.equals("@chua")) return "khối chứa đồ";
		if (muc.startsWith("@")) return TEN_NHOM.getOrDefault(muc.substring(1), muc.substring(1)).toLowerCase(Locale.ROOT);
		if (muc.equals("#minecraft:anvil")) return "đe";
		return muc.startsWith("#") ? muc.substring(muc.indexOf(':') + 1) : tenLoai(muc);
	}

	// ---------- Màn sổ nhà ----------
	private static Man manSo(ServerPlayer p) {
		Man m = new Man("maiamso", "Sổ nhà");
		if (dongLai(m)) return m;
		SoNha.Lo l = nhaDangXem(p);
		if (l == null) return m.them(Khoi.dong("Bạn chưa có nhà.")).nut("maiam", "Quay về");
		m.them(Khoi.dong(l.ten));
		if (l.chuyen.isEmpty()) m.them(Khoi.dong("Chưa có chuyện nào.").mau("gray"));
		for (int i = l.chuyen.size() - 1; i >= Math.max(0, l.chuyen.size() - CHUYEN_HIEN); i--) m.them(Khoi.muc(ChuyenNha.chu(l.chuyen.get(i))));
		List<String> ky = new ArrayList<>();
		MonKhoe.KY_VAT.forEach((ma, k) -> {
			int n = l.khach.getOrDefault(ma, 0);
			if (n <= 0) return;
			m.them(Khoi.muc("Khách đã quen: " + k.khach() + " (" + Math.min(n, 3) + "/3 chuyện)."));
			if (n >= 3) ky.add(k.khach());
		});
		if (!ky.isEmpty()) m.them(Khoi.dong("Kỷ vật của: " + String.join(", ", ky) + ".").mau("gold"));
		MonKhoe.cuaNha(l).stream().limit(NHAN_HIEN).forEach(k -> m.them(Khoi.muc(k.ten() + " khoe: " + MonKhoe.tenMon(k) + ".").mon(k.mon())));
		l.loi.values().stream().sorted(Comparator.comparingLong(SoNha.Loi::ngay).reversed()).limit(NHAN_HIEN)
			.forEach(x -> m.them(Khoi.muc(x.ten() + " nhắn: " + x.chu())));
		m.them(Khoi.dong("Để lại lời nhắn: /maiam nhan <chữ>").mau("gray"));
		if (l == SoNha.loCua(p.getUUID())) {
			m.nut("khoe", "Khoe món đang cầm").nut(new Nut("bokhoe", "Bỏ khoe", !l.khoe.containsKey(p.getUUID())));
		}
		return m.nut("maiam", "Quay về");
	}

	// ---------- Nút và lệnh ----------
	/** Một nút của màn man; điều kiện kiểm lại theo trạng thái hiện tại. */
	static void bam(ServerPlayer p, String man, String nut) {
		if (!CongTac.bat("maiam")) {
			noi(p, "Nút này cũ rồi, mở lại màn hình nhé.");
			return;
		}
		switch (nut) {
			case "maiam" -> ManHinh.mo(p, "maiam");
			case "tiennghi" -> ManHinh.mo(p, "maiamdo");
			case "so" -> ManHinh.mo(p, "maiamso");
			default -> doiDuLieu(p, man, nut);
		}
	}

	private static void doiDuLieu(ServerPlayer p, String man, String nut) {
		String loi = Bep.chan(p);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		switch (nut) {
			case "nang" -> {
				loi = NangLo.lyDo(p);
				if (loi != null) noi(p, loi);
				else if (NangLo.nang(p)) noi(p, "Lò của bạn lên bậc " + NangLo.bac(p) + ".");
				else noi(p, "Chưa nâng được, thử lại nhé.");
			}
			case "do" -> {
				loi = DoNha.xin(p);
				noi(p, loi != null ? loi : "Bắt đầu đo nhà, xong sẽ báo ở thanh hành động.");
			}
			case "nhan" -> xong(p, Bep.nhan(p), "Bếp này đã là lò của nhà bạn.");
			case "chung" -> xong(p, Bep.oChung(p), "Bạn đã dọn vào ở chung.");
			case "doi", "roi" -> {
				// lần bấm đầu chỉ gửi màn có nút xác nhận
				ManHinh.gui(p, ghiLai(man(p, nut)));
				return;
			}
			case "doi:xacnhan" -> xong(p, Bep.doi(p), "Đã dời lò tới bếp này.");
			case "roi:xacnhan" -> xong(p, Bep.roi(p), "Bạn đã rời nhà.");
			case "khoe" -> xong(p, MonKhoe.khoe(p), "Món đã được bày trên lò.");
			case "bokhoe" -> {
				MonKhoe.boKhoe(p);
				noi(p, "Đã bỏ khoe món.");
			}
			default -> {
				if (!nut.startsWith("nep:")) return;
				for (Nep.Loai l : Nep.Loai.values()) {
					if (!nut.equals("nep:" + l.ma)) continue;
					loi = Nep.doi(p, l);
					if (loi != null) noi(p, loi);
				}
			}
		}
		ManHinh.mo(p, man);
	}

	private static void xong(ServerPlayer p, String loi, String duoc) {
		noi(p, loi != null ? loi : duoc);
	}

	private static void lenh(ServerPlayer p, String[] a) {
		if (a.length == 0) {
			ManHinh.mo(p, "maiam");
			return;
		}
		String chu = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
		switch (a[0]) {
			case "ten" -> datTen(p, chu);
			case "nhan" -> xong(p, MonKhoe.nhan(p, chu), "Đã để lại lời nhắn.");
			default -> noi(p, "Gõ /maiam, /maiam ten <chữ> hoặc /maiam nhan <chữ>.");
		}
	}

	private static void datTen(ServerPlayer p, String chu) {
		String loi = Bep.chan(p);
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		String gon = MonKhoe.sach(chu, TEN_TOI_DA);
		if (loi == null && l == null) loi = "Bạn chưa có nhà.";
		if (loi == null && !p.getUUID().equals(l.chu)) loi = "Chỉ chủ nhà mới đặt tên được.";
		if (loi == null && gon.isEmpty()) loi = "Tên đang trống.";
		if (loi == null) l.ten = gon;
		xong(p, loi, "Đã đặt tên nhà.");
	}

	private static void noi(ServerPlayer p, String t) {
		loiCuoi = t;
		p.sendSystemMessage(Component.literal(t).withStyle(x -> x.withInsertion("qt:hien")));
	}
}
