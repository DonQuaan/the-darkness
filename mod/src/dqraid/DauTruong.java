package dqraid;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dqboss.RaidApi;
import dqchung.CongTac;
import dqchung.Dia;
import dqchung.Guc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Đấu trường raid (công tắc "g3.dautruong"): ai bấm đồng ý thì được đưa vào, quái bị giữ trên sàn, chết thì hồi sinh trong sân, hết trận thì về chỗ cũ.
 * Chỗ đặt nằm trong world/quantri/dautruong.json chứ không nằm trong mã. Chưa dựng hoặc công tắc tắt thì raid diễn ra ở nhà như trước.
 */
final class DauTruong {
	/** Tâm sàn (y là lớp khối của mặt sàn). */
	static final class Cho {
		String chieu = "minecraft:overworld";
		int x, y, z;
		/** Bậc cửa của bốn cổng so với mặt sàn. */
		int[] bac = {3, 3, 3, 3};
		boolean xong;
		/** Song sắt đang hạ. */
		boolean dong;
		/** Vừa dựng xong, chunk có thể chưa ghi hết xuống đĩa: bật lại sau khi sập thì soát lại từng ô. */
		boolean kiem;
		/** Đuốc nhặt được trong nền, trả vào rương khi dựng xong. */
		int duoc;
		/** Bốn rương đôi: tám ô {x, y, z}, và hướng mặt rương. */
		List<int[]> ruong = new ArrayList<>();
		String huong = "north";
		String chieuRuong = "minecraft:overworld";

		BlockPos o(int dx, int dy, int dz) {
			return new BlockPos(x + dx, y + dy, z + dz);
		}
	}

	/** Chỗ đứng trước khi vào trận. */
	record ViTriCu(String chieu, double x, double y, double z, float yaw, float pitch) {}

	private static final Gson GSON = new Gson();
	/** Hết trận thì đợi chừng này tick rồi mới đưa về, để nhặt đồ và ăn mừng. */
	static final int DOI_VE = 200;
	/** Trận không còn ai trong đấu trường chừng này tick thì khép lại. */
	static final int VANG_HET = 3600;
	private static final int VE_SAN = 100;
	static @Nullable Cho cho;
	static @Nullable Path tep;
	/** Lúc máy dựng hay song sắt của chính đấu trường đang đổi khối; và lúc admin mở khoá để sửa tay. */
	static boolean duocDoi, moKhoa;
	/** Tick server được phép đưa mọi người về. */
	static int veLuc;
	private static int nhip;
	/** Sổ đọc không được: không tự tìm chỗ, không dựng cái mới, kẻo mất bản chép đất đá của cái cũ. */
	static boolean hong;
	/** Bật server xong phải đối chiếu song sắt với khối thật một lần. */
	private static boolean doiChieu;
	/** Ra khỏi đấu trường liền chừng này giây thì coi như đã tự rời trận. */
	static final int RA_NGOAI = 15;

	private DauTruong() {}

	// ---------- Sổ ----------
	static void mo(MinecraftServer s) {
		docSo(s, s.getWorldPath(LevelResource.ROOT).resolve("quantri/dautruong.json"));
	}

	static void docSo(MinecraftServer s, Path t0) {
		cho = null;
		moKhoa = duocDoi = hong = false;
		doiChieu = true;
		veLuc = 0;
		tep = t0;
		if (Files.exists(tep)) {
			try {
				String t = Files.readString(tep).strip();
				cho = GSON.fromJson(t, Cho.class);
				if (cho == null && !t.equals("null")) throw new java.io.IOException("tep rong"); // "null" là đã gỡ
				if (cho != null && (cho.chieu == null || cho.bac == null || cho.bac.length != 4 || cho.ruong == null || cho.ruong.stream().anyMatch(o -> o == null || o.length != 3))) throw new java.io.IOException("thieu truong");
				if (cho != null) for (String x : cho.ruong.isEmpty() ? List.of(cho.chieu) : java.util.Arrays.asList(cho.chieu, cho.chieuRuong))
					if (x == null || net.minecraft.resources.Identifier.tryParse(x) == null || Raid.san(s, x) == null) throw new java.io.IOException("khong co the gioi " + x);
			} catch (Exception e) {
				cho = null;
				hong = true;
				try {
					Files.copy(tep, tep.resolveSibling(tep.getFileName() + ".hong"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} catch (java.io.IOException x) {
					DqRaid.LOG.error("[DauTruong] khong chep duoc ban hong: {}", x.toString());
				}
				DqRaid.LOG.error("[DauTruong] khong doc duoc {}, raid dien ra o nha: {}", tep, e.toString());
			}
		}
		XayDau.mo(s);
		XayDau.TimCho.het = Files.exists(tep) && cho == null; // đã gỡ hoặc sổ hỏng: không tự dựng lại chỗ khác
	}

	static void dongSo() {
		if (cho != null && cho.xong && cho.kiem && !XayDau.dangVa()) { // tắt tử tế: ngay sau đây game ghi mọi chunk
			cho.kiem = false;
			luu();
		}
		XayDau.quen();
		cho = null;
		tep = null;
	}

	static void luu() {
		if (tep == null || hong) return; // sổ hỏng thì để nguyên cho người ta cứu
		Dia.viet(tep, cho == null ? "null" : GSON.toJson(cho));
	}

	/** Sổ đọc được nhưng không khớp thế giới này: coi như sổ hỏng. Giữ nguyên tệp, không khoá vùng ấy nữa, raid về nhà. */
	static void boSo() {
		cho = null;
		hong = true;
		if (Raid.so.phien != null) Raid.so.phien.dauTruong = false;
	}

	/** Đặt cửa, cây cao, giường ở sát ngoài mà nửa kia lọt vào vùng khoá thì chỉ còn nửa cái: không cho đặt. */
	static boolean nuaLot(ServerPlayer p, InteractionHand tay, BlockHitResult cham) {
		if (cho == null || !(p.getItemInHand(tay).getItem() instanceof BlockItem m)) return false;
		Block b = m.getBlock();
		boolean cao = b instanceof DoorBlock || b instanceof DoublePlantBlock;
		if (!cao && !(b instanceof BedBlock)) return false;
		BlockPos o = new BlockPlaceContext(p, tay, p.getItemInHand(tay), cham).getClickedPos();
		return !khoa(p.level(), o) && khoa(p.level(), cao ? o.above() : o.relative(p.getDirection()));
	}

	static boolean bat() {
		return CongTac.bat("g3.dautruong");
	}

	/** Raid sắp mở có diễn ra trong đấu trường không. */
	static boolean dungDuoc() {
		return bat() && cho != null && cho.xong && !XayDau.dangXem();
	}

	static @Nullable ServerLevel san(MinecraftServer s) {
		return cho == null ? null : Raid.san(s, cho.chieu);
	}

	/** Phiên raid hiện tại diễn ra trong đấu trường. */
	static boolean coPhien() {
		return Raid.so.phien != null && Raid.so.phien.dauTruong && cho != null;
	}

	// ---------- Vùng ----------
	private static boolean cungChieu(Level w) {
		return cho != null && w.dimension().identifier().toString().equals(cho.chieu);
	}

	/** Khoảng cách bát giác tới tâm sàn, tính theo toạ độ thực thể. */
	static double cach(double x, double z) {
		return BanVe.cach(x - cho.x - 0.5, z - cho.z - 0.5);
	}

	/** Trong khuôn đấu trường: sàn, khán đài, hầm cổng, khoảng trời phía trên. */
	static boolean trongVung(Entity e) {
		return cungChieu(e.level()) && cach(e.getX(), e.getZ()) <= BanVe.R + 0.5 && e.getY() >= cho.y - 1 && e.getY() <= cho.y + BanVe.CAO + 4;
	}

	static boolean trongSan(Entity e) {
		return cach(e.getX(), e.getZ()) <= BanVe.SAN + 0.5;
	}

	private static @Nullable BanVe banVe;
	private static @Nullable Cho cuaBanVe;

	/** Bản vẽ của đấu trường đang có, dựng một lần rồi giữ. */
	private static BanVe banVe() {
		if (banVe == null || cuaBanVe != cho) {
			banVe = new BanVe(cho.bac);
			cuaBanVe = cho;
		}
		return banVe;
	}

	/** Ô được bảo vệ. Gọi ở mỗi lần đổi khối của server nên so số nguyên trước, so tên chiều sau. */
	static boolean khoa(Level w, BlockPos p) {
		Cho c = cho;
		if (c == null || duocDoi || moKhoa) return false;
		int dx = p.getX() - c.x, dy = p.getY() - c.y, dz = p.getZ() - c.z;
		if (BanVe.trong(dx, dy, dz) && (BanVe.vong(dx, dz) <= BanVe.R || banVe().lay(dx, dy, dz) > BanVe.TRONG)) return cungChieu(w); // vế sau: mũ tháp chìa ra ngoài chân tường
		return Kho.giu(w, p);
	}

	// ---------- Vào, ra ----------
	private static boolean tra(ServerPlayer p, String t) {
		p.sendSystemMessage(Raid.hien(t, ChatFormatting.RED), false);
		return false;
	}

	/** Người đã đồng ý và đang có mặt trong khuôn đấu trường. */
	static List<ServerPlayer> thanhVien(MinecraftServer s) {
		Raid.Phien p = Raid.so.phien;
		return p == null ? List.of() : Raid.online(s).stream().filter(x -> p.thamGia.contains(x.getStringUUID()) && trongVung(x)).toList();
	}

	/** Chiều có trận của hệ raid khác: ai đang ở đó thì không kéo đi, cũng không ghi đó là chỗ cũ. Chưa có chiều ấy thì câu xét luôn sai. */
	static String sanKhac = "thapdem:san";

	private static boolean oSanKhac(ServerPlayer x) {
		return x.level().dimension().identifier().toString().equals(sanKhac);
	}

	static boolean laThanhVien(ServerPlayer x) {
		return coPhien() && Raid.so.phien.thamGia.contains(x.getStringUUID());
	}

	static MutableComponent loiMoi(String dau) {
		return Raid.hien(dau, ChatFormatting.GOLD).append(Chuong.nut("[Đồng ý tham gia]", "/dq thamgia"));
	}

	/** Mời những ai chưa đồng ý. */
	static void moi(MinecraftServer s, String dau) {
		for (ServerPlayer x : Raid.online(s)) if (!laThanhVien(x)) x.sendSystemMessage(loiMoi(dau), false);
	}

	/** "/dq thamgia": nhớ chỗ đang đứng rồi đưa vào sân. Bấm lại được khi lỡ ra ngoài; chỗ cũ đã nhớ thì giữ nguyên. */
	static boolean thamGia(ServerPlayer p) {
		if (p.isSpectator() || !p.isAlive()) return false;
		if (Guc.dangGuc(p)) return tra(p, Guc.CHUA_DUNG);
		if (oSanKhac(p)) return tra(p, "Bạn đang ở trong sân đấu, ra ngoài rồi bấm lại.");
		if (!coPhien()) return tra(p, "Lúc này không có raid nào đang gọi người.");
		Raid.Phien ph = Raid.so.phien;
		boolean moiVao = ph.thamGia.add(p.getStringUUID());
		if (!moiVao && trongVung(p)) return tra(p, "Bạn đang ở trong đấu trường rồi.");
		vao(p);
		if (moiVao) {
			long n = Raid.online(p.level().getServer()).stream().filter(DauTruong::laThanhVien).count();
			Raid.noi(p.level().getServer(), "⚔ " + p.getGameProfile().name() + " vào đấu trường (" + n + " người).", ChatFormatting.YELLOW);
			p.sendSystemMessage(Raid.hien("Hết trận bạn sẽ được đưa về đúng chỗ cũ. ", ChatFormatting.GRAY).append(Chuong.nut("[Rời trận]", "/dq roitran")), false);
		}
		Raid.luu();
		return true;
	}

	/** "/dq roitran": về chỗ cũ ngay. */
	static boolean roiTran(ServerPlayer p) {
		if (!p.isAlive() || !Raid.so.veCho.containsKey(p.getStringUUID())) return tra(p, "Bạn không ở trong trận nào.");
		if (coPhien() && Raid.so.phien.thamGia.remove(p.getStringUUID()))
			Raid.noi(p.level().getServer(), p.getGameProfile().name() + " rời đấu trường.", ChatFormatting.GRAY);
		return ve(p);
	}

	/** Nhớ chỗ cũ (nếu chưa nhớ) rồi đưa vào sân. Cửa này cũng cho hệ raid khác dùng. */
	static boolean vao(ServerPlayer p) {
		ServerLevel w = cho == null ? null : san(p.level().getServer());
		if (w == null) return false;
		Vec3 v = trongVung(p) ? truocCua(w, p) : p.position(); // bấm lúc đang tham quan trong sân: chỗ về là ngoài cổng
		Raid.so.veCho.computeIfAbsent(p.getStringUUID(), k -> new ViTriCu(p.level().dimension().identifier().toString(), v.x, v.y, v.z, p.getYRot(), p.getXRot()));
		Raid.so.veLuu.remove(p.getStringUUID());
		Raid.luu(); // ghi trước khi đi: sập giữa chừng vẫn biết đường về
		dua(p, w, new BlockPos(cho.x, cho.y + 1, cho.z), () -> cho == null ? null : choVao(w), true);
		return true;
	}

	/** Đưa về chỗ đã nhớ rồi xoá khỏi sổ. false = không có gì để về. */
	static boolean ve(ServerPlayer p) {
		String u = p.getStringUUID();
		ViTriCu c = Raid.so.veCho.get(u);
		if (c == null) return false;
		MinecraftServer s = p.level().getServer();
		ServerLevel w = Raid.san(s, c.chieu);
		if (w == null) { // chiều đó không còn: về điểm hồi sinh của thế giới
			w = s.overworld();
			BlockPos o = w.getRespawnData().pos();
			c = new ViTriCu("", o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		}
		ServerLevel dich = w;
		ViTriCu cu = c;
		dua(p, w, BlockPos.containing(c.x, c.y, c.z), () -> {
			ViTriCu nho = Raid.so.veCho.remove(u);
			if (nho == null) return null; // lượt trước đã đưa về
			Raid.so.veLuu.put(u, nho);
			Raid.luu();
			return choVe(dich, p, cu);
		}, false);
		return true;
	}

	/** Đúng chỗ cũ nếu còn đứng được; bị lấp thì ô trống gần nhất; đang bay hay đang rơi lúc bấm thì xuống mặt đất ngay dưới. */
	static Vec3 choVe(ServerLevel w, ServerPlayer p, ViTriCu c) {
		Vec3 v = new Vec3(c.x, c.y, c.z);
		AABB hop = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(v).deflate(1e-3);
		if (!w.noCollision(p, hop)) {
			Vec3 gan = Chuong.choDung(w, p, BlockPos.containing(v));
			return gan != null ? gan : v;
		}
		for (int i = 0; i <= 3; i++) {
			BlockPos o = BlockPos.containing(v.x, v.y - 0.1 - i, v.z);
			if (!w.getBlockState(o).getCollisionShape(w, o).isEmpty() || !w.getFluidState(o).isEmpty()) return v;
		}
		int mat = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(v.x), (int) Math.floor(v.z));
		for (int y = (int) Math.floor(v.y) - 4; y > w.getMinY(); y--) {
			BlockPos o = BlockPos.containing(v.x, y, v.z);
			if (w.getBlockState(o).getCollisionShape(w, o).isEmpty()) continue;
			Vec3 dat = Chuong.choDung(w, p, o.above());
			return dat != null ? dat : new Vec3(v.x, y + 1, v.z);
		}
		Vec3 dat = Chuong.choDung(w, p, new BlockPos((int) Math.floor(v.x), mat, (int) Math.floor(v.z)));
		if (dat != null) return dat;
		BlockPos o = w.getRespawnData().pos(); // dưới chân là vực không đáy
		return Vec3.atBottomCenterOf(o);
	}

	/** Mặt đất ngay ngoài cổng nam. */
	private static Vec3 truocCua(ServerLevel w, ServerPlayer p) {
		int x = cho.x, z = cho.z + BanVe.R + 3;
		w.getChunk(x >> 4, z >> 4);
		BlockPos o = new BlockPos(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		Vec3 v = Chuong.choDung(w, p, o);
		return v != null ? v : Vec3.atBottomCenterOf(o);
	}

	interface Dich {
		@Nullable Vec3 tinh();
	}

	/** Nạp chunk đích ở luồng nền rồi mới đi, không bắt game đợi đĩa. */
	private static void dua(ServerPlayer p, ServerLevel w, BlockPos o, Dich dich, boolean vaoSan) {
		Runnable di = () -> {
			if (p.hasDisconnected() || p.isRemoved() || !p.isAlive()) return;
			if (vaoSan && !Raid.so.veCho.containsKey(p.getStringUUID())) return;
			Vec3 v = dich.tinh();
			if (v == null) return;
			if (p.isSleeping()) p.stopSleeping();
			p.stopRiding();
			float yaw = p.getYRot(), pitch = p.getXRot();
			if (vaoSan) {
				yaw = (float) Math.toDegrees(Math.atan2(v.x - cho.x - 0.5, cho.z + 0.5 - v.z));
				pitch = 0;
			}
			p.teleportTo(w, v.x, v.y, v.z, Set.of(), yaw, pitch, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			w.playSound(null, p.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 0.7f);
			if (!vaoSan) p.sendSystemMessage(Raid.hien("✦ Đã về chỗ cũ.", ChatFormatting.GREEN), false);
			else Raid.veSan(p);
		};
		ChunkPos c = ChunkPos.containing(o);
		if (w.getChunkSource().getChunkNow(c.x(), c.z()) != null) di.run();
		else w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, c, 2).thenRunAsync(di, w.getServer());
	}

	/** Một trong tám chỗ đứng quanh sàn, chỗ xa quái nhất. */
	static Vec3 choVao(ServerLevel w) {
		List<Vec3> ds = new ArrayList<>();
		for (int[] c : BanVe.choDung()) ds.add(Vec3.atBottomCenterOf(cho.o(c[0], 1, c[1])));
		List<Entity> quai = quaiCanGiu();
		int i = w.getRandom().nextInt(ds.size()); // không có quái thì trải đều
		if (quai.isEmpty()) return ds.get(i);
		return ds.stream().max(Comparator.comparingDouble(v -> quai.stream().mapToDouble(q -> q.position().distanceTo(v)).min().orElse(0))).orElseThrow();
	}

	/** Người đã đồng ý mà chết thì hồi sinh trong sân. Chỉ thay chỗ đến, không đụng điểm hồi sinh của họ. */
	public static @Nullable TeleportTransition hoiSinh(ServerPlayer p, TeleportTransition.PostTeleportTransition sau) {
		if (!laThanhVien(p) || !Raid.so.veCho.containsKey(p.getStringUUID())) return null;
		ServerLevel w = san(p.level().getServer());
		if (w == null) return null;
		w.getChunk(cho.o(0, 1, 0));
		Vec3 v = choVao(w);
		return new TeleportTransition(w, v, Vec3.ZERO, (float) Math.toDegrees(Math.atan2(v.x - cho.x - 0.5, cho.z + 0.5 - v.z)), 0, sau);
	}

	// ---------- Mỗi tick ----------
	static void tick(MinecraftServer s) {
		XayDau.tick(s);
		nhip++;
		if (nhip % 20 == 0) {
			if (Raid.so.veCho.isEmpty()) veLuc = 0;
			else traVe(s);
			Kho.gom(s, false);
			Kho.doiTem(s);
		}
		Kho.daGhi(s);
		if (cho == null || !cho.xong) return;
		boolean danh = coPhien() && Raid.so.phien.gd.equals("DANH");
		if (nhip % 20 == 0) {
			ServerLevel w = san(s);
			if (w != null && (cho.dong != danh || doiChieu) && !XayDau.dangVa() && !XayDau.dangXem() && w.isLoaded(cho.o(0, 0, 0))) {
				doiChieu = false;
				songSat(w, danh);
			}
		}
		if (!coPhien()) return;
		if (nhip % 20 == 0) raNgoai(s);
		if (nhip % VE_SAN == 0 || danh && Raid.so.phien.tuoi == 1) {
			ServerLevel w = san(s);
			if (w != null) w.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(cho.o(0, 0, 0)), 4); // vé sống 15 giây: cả nhóm cùng chết thì sân vẫn không bị gỡ nạp
			Kho.giuNap(s);
		}
		if (danh) giuSan(s, nhip % 20 == 0);
	}

	/** Đã đồng ý mà tự đi khỏi (ra cổng, dùng lệnh dịch chuyển): thôi là người của trận, và cũng không bị kéo về chỗ cũ nữa. */
	private static void raNgoai(MinecraftServer s) {
		Raid.Phien ph = Raid.so.phien;
		for (ServerPlayer x : Raid.online(s)) {
			String u = x.getStringUUID();
			if (!ph.thamGia.contains(u)) continue;
			if (trongVung(x) || !x.isAlive() || Guc.dangGuc(x)) ph.ngoai.remove(u);
			else if (ph.ngoai.merge(u, 1, Integer::sum) >= RA_NGOAI) {
				ph.ngoai.remove(u);
				ph.thamGia.remove(u);
				Raid.so.veCho.remove(u);
				Raid.luu();
				x.sendSystemMessage(loiMoi("Bạn đã ra khỏi đấu trường nên không còn trong trận. Muốn vào lại thì bấm "), false);
			}
		}
	}

	/** Đưa những ai còn nợ đường về: hết trận, vừa vào lại sau khi server tắt, hoặc chưa đồng ý vào trận đang dở. */
	private static void traVe(MinecraftServer s) {
		if (s.getTickCount() < veLuc) return;
		for (ServerPlayer x : Raid.online(s)) {
			if (!Raid.so.veCho.containsKey(x.getStringUUID()) || laThanhVien(x) || !x.isAlive() || Guc.dangGuc(x) || oSanKhac(x)) continue;
			ve(x);
		}
	}

	/** Trận vừa kết thúc: hẹn giờ đưa về. */
	static void henVe(MinecraftServer s) {
		Kho.gom(s, true);
		if (Raid.so.veCho.isEmpty()) return;
		veLuc = s.getTickCount() + DOI_VE;
		for (ServerPlayer x : Raid.online(s)) if (Raid.so.veCho.containsKey(x.getStringUUID()))
			x.sendSystemMessage(Raid.hien("Về chỗ cũ sau " + DOI_VE / 20 + " giây. ", ChatFormatting.GRAY).append(Chuong.nut("[Về ngay]", "/dq roitran")), false);
	}

	// ---------- Giữ trong sân ----------
	private static List<Entity> quaiCanGiu() {
		List<Entity> ds = new ArrayList<>();
		for (Raid.Con c : Raid.quai.values()) ds.add(c.m);
		for (Raid.Con c : Raid.sot.values()) ds.add(c.m);
		ds.addAll(Chan.conKeo());
		if (Raid.bossMod != null) ds.add(Raid.bossMod);
		if (Raid.bossDq != null && Raid.bossDq.than() != null) ds.add(Raid.bossDq.than());
		ds.removeIf(Entity::isRemoved);
		return ds;
	}

	/** Mỗi tick cho quái trong sổ, mỗi giây quét thêm con lạ mang dấu raid; người trong trận mà trèo ra khán đài thì đưa lại xuống sàn. */
	private static void giuSan(MinecraftServer s, boolean ky) {
		for (Entity e : quaiCanGiu()) giu(e);
		if (!ky) return;
		ServerLevel w = san(s);
		if (w == null) return;
		AABB hop = new AABB(cho.o(0, 0, 0)).inflate(BanVe.R + 48, 64, BanVe.R + 48);
		for (Mob m : w.getEntitiesOfClass(Mob.class, hop, Chan::cuaRaid)) giu(m);
		for (ServerPlayer x : Raid.online(s)) { // chưa đồng ý mà đứng trên sàn (tham quan, tới chỗ bạn): đưa ra ngoài cổng, không nhốt cùng quái
			if (laThanhVien(x) || !x.isAlive() || x.isCreative() || Guc.dangGuc(x) || Raid.so.veCho.containsKey(x.getStringUUID()) || !trongVung(x) || cach(x.getX(), x.getZ()) > BanVe.SAN + 1.2) continue;
			Vec3 v = truocCua(w, x);
			x.stopRiding();
			x.teleportTo(w, v.x, v.y, v.z, Set.of(), x.getYRot(), x.getXRot(), true);
			x.resetFallDistance();
			x.sendSystemMessage(loiMoi("Trận đang đánh, sàn đấu chỉ dành cho người đã đồng ý. "), false);
		}
		for (ServerPlayer x : thanhVien(s)) {
			if (!x.isAlive() || x.isCreative() || Guc.dangGuc(x) || cach(x.getX(), x.getZ()) <= BanVe.SAN + 1.2) continue;
			Vec3 v = keoVao(x.position(), 3);
			x.stopRiding();
			x.teleportTo(w, v.x, cho.y + 1, v.z, Set.of(), x.getYRot(), x.getXRot(), true);
			x.resetFallDistance();
			x.sendSystemMessage(Raid.hien("Trận đang đánh: ở lại trên sàn đấu nhé.", ChatFormatting.YELLOW), true);
		}
	}

	private static Vec3 keoVao(Vec3 v, double le) {
		double c = cach(v.x, v.z), k = Math.min(1, (BanVe.SAN - le) / Math.max(1, c));
		return new Vec3(cho.x + 0.5 + (v.x - cho.x - 0.5) * k, v.y, cho.z + 0.5 + (v.z - cho.z - 0.5) * k);
	}

	/** Ra khỏi mép sàn, chìm dưới sàn hay bay quá cao thì kéo lại ngay. true = vừa phải kéo. */
	static boolean giu(Entity e) {
		if (e.isRemoved() || !cungChieu(e.level())) return false;
		boolean boss = Raid.bossDq != null && e == Raid.bossDq.than(); // boss có chiêu độn thổ, bay lên: chỉ chặn khi đi quá xa
		double duoi = cho.y + (boss ? -10 : 0.4), tren = cho.y + (boss ? BanVe.CAO : 32);
		if (trongSan(e) && e.getY() >= duoi && e.getY() <= tren) return false;
		Vec3 v = keoVao(e.position(), 1 + e.getBbWidth() / 2);
		if (e.isPassenger()) e.stopRiding();
		e.teleportTo(v.x, Math.clamp(e.getY(), cho.y + 1.0, tren - 2), v.z);
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		return true;
	}

	/** Chỗ quái ra: trên sàn, cách mọi người càng xa càng tốt, ít nhất 8 khối. */
	static @Nullable Vec3 choTha(ServerLevel w, List<ServerPlayer> nguoi, EntityType<?> loai, RandomSource r) {
		Vec3 tot = null;
		double diem = 8;
		double le = 1.5 + loai.getDimensions().width() / 2;
		for (int i = 0; i < 24; i++) {
			int x = r.nextInt(2 * BanVe.SAN + 1) - BanVe.SAN, z = r.nextInt(2 * BanVe.SAN + 1) - BanVe.SAN;
			if (BanVe.cach(x, z) > BanVe.SAN - le) continue;
			Vec3 c = Vec3.atBottomCenterOf(cho.o(x, 1, z));
			double gan = nguoi.stream().mapToDouble(p -> p.position().distanceTo(c)).min().orElse(99);
			if (gan <= diem || !w.noCollision(loai.getDimensions().makeBoundingBox(c))) continue;
			tot = c;
			diem = gan;
			if (gan >= Canh.GAN_NHAT + 4) break;
		}
		return tot;
	}

	/** Hạ hay kéo song sắt ở bốn cổng. Đứng ngay chỗ song sắt thì bị đẩy vào sàn trước. */
	private static void songSat(ServerLevel w, boolean dong) {
		BanVe v = banVe();
		duocDoi = true;
		try {
			for (int[] o : v.song) {
				BlockPos p = cho.o(o[0], o[1], o[2]);
				if (w.getBlockState(p).isAir() || w.getBlockState(p).is(Blocks.IRON_BARS)) w.setBlock(p, (dong ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
			}
		} finally {
			duocDoi = false;
		}
		cho.dong = dong;
		luu();
		w.playSound(null, cho.o(0, 1, 0), dong ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 6, 0.5f);
	}

	// ---------- Cho trang quản trị, lệnh ----------
	static JsonObject xem(MinecraftServer s) {
		JsonObject o = new JsonObject();
		o.addProperty("congTac", bat());
		o.addProperty("co", cho != null);
		o.addProperty("xong", cho != null && cho.xong);
		o.addProperty("dangDung", XayDau.tienDo());
		o.addProperty("moKhoa", moKhoa);
		o.addProperty("noVe", Raid.so.veCho.size());
		if (cho != null) {
			o.addProperty("chieu", cho.chieu);
			o.addProperty("x", cho.x);
			o.addProperty("y", cho.y);
			o.addProperty("z", cho.z);
			o.add("ruong", GSON.toJsonTree(cho.ruong));
		}
		return o;
	}

}
