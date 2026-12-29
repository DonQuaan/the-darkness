package dqraid;

import dqchung.CongTac;
import dqchung.Discord;
import dqchung.Guc;
import dqchung.SoDo;
import dqchung.SuKien.TrangThaiRaid;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Chuông raid (G3): đủ số ngày thì chuông sáng và đợi người rung; Để sau, Tới căn cứ, bỏ phiếu đánh tiếp. Công tắc "g3". */
final class Chuong {
	record ViTri(String chieu, int x, int y, int z) {
		BlockPos o() {
			return new BlockPos(x, y, z);
		}
	}

	/** Một mình thì phải rung lần hai trong chừng này tick. */
	private static final int HAN_RUNG_LAI = 200;
	/** Một phút cuối trước hạn thì hỏi có đánh tiếp không. */
	static final int HOI_TRUOC = 1200;
	static final int LAN_THEM_TOI_DA = 2;
	/** Bộ tự kiểm thay để đếm số tin gửi đi. */
	static Consumer<String> guiTin = Discord::gui;
	static final List<Consumer<ServerPlayer>> truocKhiToi = new CopyOnWriteArrayList<>();
	/** Chuông được đăng ký trước khi sổ raid mở: giữ lại để ghi sau. */
	static @Nullable ViTri choDat;
	private static @Nullable UUID rungAi;
	private static int rungLuc;
	private static int bamCuoi;

	private Chuong() {}

	static boolean bat() {
		return CongTac.bat("g3");
	}

	static TrangThaiRaid hienTai() {
		Raid.Phien p = Raid.so.phien;
		if (p != null) return p.gd.equals("DANH") ? TrangThaiRaid.DANH : TrangThaiRaid.BAO;
		return Raid.so.sang && bat() ? TrangThaiRaid.SANG : TrangThaiRaid.NGU;
	}

	// ---------- Chuông sáng ----------
	/** Lần đầu lên bản này: bỏ raid cũ còn dở, cho chuông sáng sẵn. */
	static void lenBan(MinecraftServer s) {
		if (Raid.so.phien != null) Raid.xoa();
		Raid.so.ngayXong = Raid.homNay(s) - CauHinh.chuKyCua(Raid.so.soRaid);
		Raid.luu();
	}

	/** Mỗi giây khi không có phiên raid. Chuông đã sáng thì đợi mãi, không cộng dồn. */
	static void xet(MinecraftServer s) {
		Raid.So so = Raid.so;
		if (so.ngayXong == Raid.CHUA) lenBan(s);
		long nay = Raid.homNay(s);
		if (so.ngayXong > nay) so.ngayXong = nay; // admin chỉnh giờ lùi: đếm lại từ hôm nay
		so.kXong = Raid.ngayNay(s) / CauHinh.chuKy; // lịch cũ đi theo, để tắt công tắc không nổ raid ngay
		if (!so.sang) {
			if (nay - so.ngayXong < CauHinh.chuKyCua(so.soRaid) || s.overworld().getDifficulty() == Difficulty.PEACEFUL) return;
			so.sang = true;
			Raid.luu();
			Raid.noi(s, "🔔 Chuông ở căn cứ đã sáng! Khi cả nhóm sẵn sàng thì tới rung chuông.", ChatFormatting.GOLD);
			Raid.am(s, SoundEvents.BELL_BLOCK, 1);
			guiTin.accept("🔔 Chuông raid ở căn cứ đã sáng. Vào game, tới căn cứ rung chuông để đánh nhé!");
			SoDo.ghi("chuong", null, null);
		}
		ViTri c = so.chuong;
		ServerLevel w = c == null ? null : Raid.san(s, c.chieu);
		if (w != null && w.isLoaded(c.o())) w.sendParticles(ParticleTypes.END_ROD, c.x + 0.5, c.y + 0.8, c.z + 0.5, 8, 0.4, 0.4, 0.4, 0.02);
	}

	// ---------- Vị trí chuông ----------
	static void dat(ServerLevel w, BlockPos o) {
		ViTri c = new ViTri(w.dimension().identifier().toString(), o.getX(), o.getY(), o.getZ());
		if (Raid.tep == null) {
			choDat = c;
			return;
		}
		Raid.so.chuong = c;
		Raid.luu();
		DqRaid.LOG.info("[Raid] chuong dat tai {} {}", c.chieu, o.toShortString());
	}

	/** Chuông đã đăng ký còn đó (chunk chưa nạp thì coi là còn). */
	private static boolean conChuong(MinecraftServer s) {
		ViTri c = Raid.so.chuong;
		if (c == null) return false;
		ServerLevel w = Raid.san(s, c.chieu);
		return w != null && (!w.isLoaded(c.o()) || w.getBlockState(c.o()).getBlock() instanceof BellBlock);
	}

	private static boolean trongCanCu(String chieu, double x, double z) {
		return CauHinh.vung.stream().anyMatch(v -> v.chieu().equals(chieu) && v.cach(x, z) == 0);
	}

	/** Khối này có phải chuông raid không. Chưa đăng ký chuông, hay chuông đăng ký đã mất, thì chuông nào trong căn cứ cũng được. */
	static boolean laChuong(ServerLevel w, BlockPos o) {
		if (!(w.getBlockState(o).getBlock() instanceof BellBlock)) return false;
		String chieu = w.dimension().identifier().toString();
		if (conChuong(w.getServer())) return Raid.so.chuong.equals(new ViTri(chieu, o.getX(), o.getY(), o.getZ()));
		return trongCanCu(chieu, o.getX(), o.getZ());
	}

	private static boolean oChuong(ServerPlayer p) {
		String chieu = p.level().dimension().identifier().toString();
		if (!conChuong(p.level().getServer())) return trongCanCu(chieu, p.getX(), p.getZ());
		ViTri c = Raid.so.chuong;
		return c.chieu.equals(chieu) && p.position().distanceTo(Vec3.atCenterOf(c.o())) <= 8;
	}

	// ---------- Rung, Để sau, đánh tiếp ----------
	private static boolean tra(ServerPlayer p, String t) {
		p.sendSystemMessage(Raid.hien(t, ChatFormatting.RED), false);
		return false;
	}

	static Component nut(String chu, String lenh) {
		return Component.literal(chu).withStyle(x -> x.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.RunCommand(lenh)).withInsertion("qt:hien"));
	}

	/** true = đã nhận (bắt đầu đếm lùi, hoặc đang đợi rung lần hai). */
	static boolean rung(ServerPlayer p) {
		if (!bat() || p.isSpectator() || !p.isAlive()) return false;
		MinecraftServer s = p.level().getServer();
		if (Raid.so.phien != null) return tra(p, "Raid đang tới rồi.");
		if (!Raid.so.sang) return tra(p, "Chuông chưa sáng.");
		if (!oChuong(p)) return tra(p, "Bạn cần đứng cạnh chuông ở căn cứ.");
		if (s.overworld().getDifficulty() == Difficulty.PEACEFUL) return tra(p, "Thế giới đang Yên bình nên quái không tới được.");
		if (Raid.online(s).size() == 1) {
			int t = s.getTickCount();
			boolean cungNguoi = p.getUUID().equals(rungAi);
			boolean conGiu = cungNguoi && t - bamCuoi < 10; // giữ chuột thì client gửi liên tục: vẫn là một lần rung
			bamCuoi = t;
			if (conGiu) return true;
			if (!cungNguoi || t - rungLuc > HAN_RUNG_LAI) {
				rungAi = p.getUUID();
				rungLuc = t;
				p.sendSystemMessage(Raid.hien("Bạn đang chơi một mình. Rung lần nữa trong 10 giây để bắt đầu.", ChatFormatting.YELLOW), false);
				return true;
			}
		}
		rungAi = null;
		Raid.Phien ph = new Raid.Phien();
		ph.chuong = true;
		ph.dem = Raid.BAO_TRUOC;
		ph.dauTruong = DauTruong.dungDuoc();
		Raid.so.phien = ph;
		Raid.luu();
		String ten = p.getGameProfile().name();
		for (ServerPlayer x : Raid.online(s)) {
			var tin = ph.dauTruong ? DauTruong.loiMoi("🔔 " + ten + " rung chuông! Raid mở ở đấu trường sau 2 phút. ")
				: Raid.hien("🔔 " + ten + " rung chuông! Quái tới sau 2 phút. ", ChatFormatting.GOLD).append(nut("[Tới căn cứ]", "/dq cancu"));
			if (Raid.gan(x, Raid.TAM_NHA) && !daDeSau(x)) tin.append(" ").append(nut("[Để sau]", "/dq desau"));
			x.sendSystemMessage(tin, false);
			if (x.connection == null) continue;
			x.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(ph.dauTruong ? "Bấm Đồng ý trong khung chat để vào đấu trường" : "Quái tới sau 2 phút")));
			x.connection.send(new ClientboundSetTitleTextPacket(Component.literal("RAID!").withStyle(ChatFormatting.RED)));
		}
		Raid.am(s, SoundEvents.RAID_HORN.value(), 1);
		DqRaid.LOG.info("[Raid] {} rung chuong", ten);
		SoDo.ghi("rung", p.getUUID(), null);
		Raid.baoTrangThai();
		return true;
	}

	/** Mỗi người hoãn được một lần cho mỗi trận (trận kế là soRaid + 1). */
	private static boolean daDeSau(ServerPlayer p) {
		return Raid.so.deSau.getOrDefault(p.getStringUUID(), 0) == Raid.so.soRaid + 1;
	}

	static boolean deSau(ServerPlayer p) {
		if (!bat() || p.isSpectator() || !p.isAlive()) return false;
		Raid.Phien ph = Raid.so.phien;
		if (ph == null || !ph.chuong || !ph.gd.equals("BAO")) return tra(p, "Bây giờ không hoãn được.");
		if (!Raid.gan(p, Raid.TAM_NHA) && !DauTruong.laThanhVien(p)) return tra(p, "Chỉ người đang ở nhà mới bấm Để sau được.");
		if (daDeSau(p)) return tra(p, "Bạn đã dùng Để sau cho trận này rồi.");
		Raid.so.deSau.put(p.getStringUUID(), Raid.so.soRaid + 1);
		Raid.so.phien = null;
		Raid.luu();
		Raid.noi(p.level().getServer(), p.getGameProfile().name() + " bấm Để sau. Chuông vẫn sáng, rung lại khi sẵn sàng.", ChatFormatting.YELLOW);
		SoDo.ghi("desau", p.getUUID(), null);
		Raid.baoTrangThai();
		return true;
	}

	static boolean duocDanhTiep(Raid.Phien p) {
		return p.chuong && CongTac.bat("g3.danhtiep") && p.lanThem < LAN_THEM_TOI_DA && p.them == 0;
	}

	static void hoiDanhTiep(MinecraftServer s, Raid.Phien p) {
		p.hoi = true;
		p.phieu.clear();
		for (ServerPlayer x : Raid.trongTran(s))
			x.sendSystemMessage(Raid.hien("Sắp hết giờ. Còn sức không? Quá nửa bấm thì đánh thêm 20 phút. ", ChatFormatting.YELLOW).append(nut("[Đánh tiếp]", "/dq danhtiep")), false);
		Raid.luu();
	}

	static boolean danhTiep(ServerPlayer x) {
		if (!bat() || x.isSpectator()) return false;
		MinecraftServer s = x.level().getServer();
		Raid.Phien p = Raid.so.phien;
		if (p == null || !p.gd.equals("DANH") || !duocDanhTiep(p) || !p.hoi || p.tuoi >= p.han) return tra(x, "Bây giờ không bỏ phiếu được.");
		List<ServerPlayer> ds = Raid.conDung(s); // đang gục thì không bấm được, nên không tính vào số phải quá nửa
		if (!ds.contains(x)) return tra(x, "Chỉ người trong trận mới bỏ phiếu được.");
		p.phieu.add(x.getStringUUID()); // bấm lại được: có người vừa rời trận thì đếm lại
		long co = ds.stream().filter(n -> p.phieu.contains(n.getStringUUID())).count();
		if (co * 2 > ds.size()) {
			p.them = Raid.NGAY; // cộng vào lúc tới mốc, sau khi trả quà của mốc đó
			Raid.noi(s, "Quá nửa đồng ý! Tới mốc sẽ trao quà rồi đánh thêm 20 phút.", ChatFormatting.GOLD);
		} else Raid.noi(s, x.getGameProfile().name() + " muốn đánh tiếp (" + co + "/" + ds.size() + ").", ChatFormatting.YELLOW);
		Raid.luu();
		return true;
	}

	// ---------- Tới căn cứ ----------
	private static boolean choToi(boolean caKhiSang) {
		TrangThaiRaid t = hienTai();
		return t == TrangThaiRaid.BAO || caKhiSang && t == TrangThaiRaid.SANG;
	}

	/** Về cạnh chuông (chưa có chuông thì giữa căn cứ). Chunk đích chưa nạp thì nạp ở luồng nền rồi mới đi, không bắt game đợi đĩa. */
	static boolean toiCanCu(ServerPlayer p, boolean caKhiSang) {
		if (!bat() || p.isSpectator() || !p.isAlive()) return false;
		if (Guc.dangGuc(p)) return tra(p, Guc.CHUA_DUNG); // nút trong màn phím G gọi thẳng vào đây, không qua LenhChoi
		if (!choToi(caKhiSang)) return tra(p, "Chỉ bấm được trong 2 phút sau khi rung chuông.");
		MinecraftServer s = p.level().getServer();
		ViTri c = Raid.so.chuong;
		boolean coChuong = c != null;
		if (!coChuong) {
			var v = CauHinh.vung.stream().findFirst().orElse(null);
			if (v == null) return tra(p, "Chưa biết căn cứ ở đâu.");
			c = new ViTri(v.chieu(), (v.x1() + v.x2()) / 2, 0, (v.z1() + v.z2()) / 2);
		}
		ServerLevel w = Raid.san(s, c.chieu);
		if (w == null) return tra(p, "Chưa biết căn cứ ở đâu.");
		ViTri dich = c;
		Runnable di = () -> {
			if (p.hasDisconnected() || p.isRemoved() || !p.isAlive() || Guc.dangGuc(p) || !choToi(caKhiSang)) return; // có thể vừa gục trong lúc đợi nạp
			int mat = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dich.x, dich.z);
			Vec3 cho = coChuong ? choDung(w, p, dich.o()) : null;
			if (cho == null) cho = choDung(w, p, new BlockPos(dich.x, mat, dich.z));
			if (cho == null) {
				tra(p, "Chỗ đó chật quá, bạn đi bộ về giúp nhé.");
				return;
			}
			for (var f : truocKhiToi) f.accept(p); // mod khác ghi điểm Quay lại trước khi đi
			if (p.isSleeping()) p.stopSleeping();
			p.stopRiding();
			p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), p.getYRot(), p.getXRot(), true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			p.sendSystemMessage(Raid.hien("✦ Đã về tới căn cứ.", ChatFormatting.GREEN), false);
		};
		int cx = c.x >> 4, cz = c.z >> 4;
		if (w.getChunkSource().getChunkNow(cx, cz) != null) di.run();
		else w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, new ChunkPos(cx, cz), 1).thenRunAsync(di, s);
		return true;
	}

	/** Chỗ đứng lọt, có sàn, không ngập, gần điểm cho trước. */
	static @Nullable Vec3 choDung(ServerLevel w, ServerPlayer p, BlockPos goc) {
		var co = p.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		for (int r = 0; r <= 4; r++) for (int dy : new int[] {0, -1, 1, -2, 2, -3}) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
			if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
			BlockPos o = goc.offset(dx, dy, dz);
			BlockPos duoi = o.below();
			var san = w.getBlockState(duoi);
			if (san.getCollisionShape(w, duoi).isEmpty() || !san.getFluidState().isEmpty()) continue;
			if (!w.getFluidState(o).isEmpty() || !w.getFluidState(o.above()).isEmpty()) continue;
			Vec3 v = Vec3.atBottomCenterOf(o);
			if (w.noCollision(p, co.makeBoundingBox(v).deflate(1e-7))) return v;
		}
		return null;
	}

	/** Cho /raid trangthai và trang quản trị: ngày (tính từ mốc /dokho) chuông sẽ sáng. */
	static long ngayKe(MinecraftServer s) {
		long ngay = Raid.ngayNay(s);
		return Raid.so.sang || Raid.so.ngayXong == Raid.CHUA ? ngay : ngay + Math.max(0, Raid.so.ngayXong + CauHinh.chuKyCua(Raid.so.soRaid) - Raid.homNay(s));
	}

	/** Số người dự trận, cho sổ đo. */
	static void ghiKetQua(Raid.Phien p, boolean thang) {
		SoDo.ghi("raid", null, Map.of("so", p.so, "dot", p.dot, "thang", thang, "nguoi", p.nguoi.size(), "phut", p.tuoi / 1200));
	}
}
