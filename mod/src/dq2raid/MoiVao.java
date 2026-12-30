package dq2raid;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mời, đưa vào, đưa về của raid mới (MoRaid.vaoRa), trang "Raid" trong Sổ và lệnh gọi trận.
 * Chỗ cũ ghi vào hồ sơ ngay trước khi đi (khoá raid.ve.*) và chỉ xoá khi người đã đứng ở đó. Còn dấu mà đang ở chiều sân không có trận thì tự về.
 */
final class MoiVao implements Goi2, MoRaid.VaoRa, MoRaid.Nghe {
	static final int HAN_MOI = 1200;
	static final int TANG_TRAN = 9999;
	static final String CHIEU_SAN = "thapdem:san";
	/** Sau khi chốt lời mời, người bận còn được hỏi vào muộn nếu trận hiện ra trong chừng này tick. */
	private static final int CHO_TRAN = 1800;
	private static final String MAN_MOI = "raidmoi", TRANG = "raid";
	/** Khuôn đấu trường của raid cũ (bát giác, đo từ tâm mặt sàn tới hết tường) và khoảng trời phía trên nó: đúng vùng mà DauTruong coi là "ở trong". */
	static final double RONG_DAU_TRUONG = 34.5, CAO_DAU_TRUONG = 48;
	/** Dưới chân trống quá chừng này khối là sàn cũ đã mất (CongMien.rotAnToan cũng lấy 3); mất sàn thì tìm tầng dưới trong SAU_TIM khối. */
	private static final int SAU_ROI = 3, SAU_TIM = 20;

	/** Một lời mời đang mở. Chỉ có luật, thử được ngoài game. */
	static final class LoiMoi {
		final int han;
		final Set<UUID> daHoi = new LinkedHashSet<>(), dongY = new LinkedHashSet<>(), tuChoi = new LinkedHashSet<>(), choHoi = new LinkedHashSet<>();
		int tang = 1;
		String ai = "Quản trị";
		Consumer<List<ServerPlayer>> xong = ds -> {};

		LoiMoi(int nay) {
			han = nay + HAN_MOI;
		}

		void hoi(UUID id) {
			choHoi.remove(id);
			daHoi.add(id);
		}

		void tra(UUID id, boolean di) {
			hoi(id);
			(di ? dongY : tuChoi).add(id);
			(di ? tuChoi : dongY).remove(id);
		}

		void quen(UUID id) {
			for (Set<UUID> s : List.of(daHoi, dongY, tuChoi, choHoi)) s.remove(id);
		}

		/** Hết hạn, hoặc không còn ai bận và ai được hỏi cũng đã trả lời. */
		boolean chot(int nay) {
			return nay >= han || choHoi.isEmpty() && daHoi.stream().allMatch(id -> dongY.contains(id) || tuChoi.contains(id));
		}
	}

	private record ChoCu(String chieu, Vec3 cho, float huong, float nghieng) {}

	/** Một chuyến đang đợi nạp chunk; chuyến sau thay chuyến trước. tran là null với chuyến về. */
	record Di(Object dau, int luc, MoRaid.@Nullable Tran tran, Vec3 cho) {}

	private @Nullable LoiMoi loi;
	private final Set<UUID> tre = new LinkedHashSet<>(), choVe = new HashSet<>();
	private int treHan;
	/** Trận đã ngã ngũ, đang xem kết quả: không cho vào thêm. */
	private MoRaid.@Nullable Tran daXong;
	/** Người đã nhận lời nhưng đang gục, đang rơi hay sân chưa xong: đợi tới khi đi được hoặc trận dọn. */
	final Map<UUID, MoRaid.Tran> choVao = new HashMap<>();
	final Map<UUID, Di> dangDi = new HashMap<>();
	private final Map<UUID, Integer> lac = new HashMap<>(), tangDaChon = new HashMap<>();

	// ---------- Luật thuần ----------
	/** Tầng cao nhất được gọi: hơn tầng đã thắng một bậc; tắt tầng sâu thì chỉ có tầng 1. */
	static int tangToiDa(long daThang, boolean sau) {
		return sau ? (int) Math.min(TANG_TRAN - 1, Math.max(0, daThang)) + 1 : 1;
	}

	static int epTang(int chon, int toiDa) {
		return Math.max(1, Math.min(chon, toiDa));
	}

	/** Số tầng người chơi gõ; -1 khi không phải số. */
	static int soTang(String s) {
		return s.matches("[0-9]{1,4}") ? Integer.parseInt(s) : -1;
	}

	static @Nullable String lyDoBan(boolean trongSan, boolean danhBoss, boolean guc, boolean cuoi, boolean roi) {
		if (guc) return "đang gục";
		if (danhBoss) return "đang đánh boss";
		if (trongSan) return "đang ở trong sân đấu";
		if (cuoi) return "đang cưỡi";
		return roi ? "đang rơi" : null;
	}

	/** Lượn bằng cánh, hoặc đã rơi quá hai khối mà chưa chạm đất; bay kiểu sáng tạo thì không tính. */
	static boolean dangRoi(boolean chamDat, double roi, boolean bay, boolean luon) {
		return luon || !chamDat && !bay && roi > 2;
	}

	/** Đang đứng trong đấu trường của raid cũ có ô giữa mặt sàn là tam. */
	static boolean trongDauTruong(Vec3 cho, BlockPos tam) {
		double dx = Math.abs(cho.x - tam.getX() - 0.5), dz = Math.abs(cho.z - tam.getZ() - 0.5);
		return Math.max(Math.max(dx, dz), (dx + dz) * Math.sqrt(0.5)) <= RONG_DAU_TRUONG && cho.y >= tam.getY() - 1 && cho.y <= tam.getY() + CAO_DAU_TRUONG;
	}

	/** Vào muộn được khi số đợt đã qua chưa tới nửa. dot: đợt đang đánh, từ 1 (chưa mở đợt nào thì 0). */
	static boolean duocVaoTre(MoRaid.Tran t) {
		return 2 * Math.max(0, t.dot() - 1) < t.soDot();
	}

	/** Bệ vắng nhất (người đứng cách dưới 2 khối), bằng nhau thì bệ trước. */
	static int chonBe(List<Vec3> be, List<Vec3> nguoi) {
		int chon = 0;
		long it = Long.MAX_VALUE;
		for (int i = 0; i < be.size(); i++) {
			Vec3 b = be.get(i);
			long n = nguoi.stream().filter(x -> x.distanceToSqr(b) < 4).count();
			if (n < it) {
				it = n;
				chon = i;
			}
		}
		return chon;
	}

	/** Góc quay mặt theo độ của game (0 là +Z, -90 là +X) để nhìn theo hướng (dx, dz). */
	static float huong(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** Đang ở sân rồi thì chỗ đứng hiện tại không phải chỗ cũ: giữ dấu đã ghi. */
	static boolean nenGhi(boolean dangOSan) {
		return !dangOSan;
	}

	static boolean nenTuVe(boolean coDau, boolean oSan, boolean trongTran, boolean dangChoVao) {
		return coDau && oSan && !trongTran && !dangChoVao;
	}

	// ---------- Đăng ký ----------
	@Override
	public void dangKy() {
		MoRaid.vaoRa = this;
		MoRaid.NGHE.add(this);
		So2.trang(TRANG, "Raid", "Raid", "minecraft:bell", () -> Bat.co("raid2"), this::veTrang, this::bam);
		ManHinh.dangKy(MAN_MOI, (p, n) -> {
			bam(p, n);
			if (loi != null && n.equals("di")) ManHinh.mo(p, MAN_MOI); // "Để sau" thì để màn tự đóng
		}, this::manMoi);
		LenhChoi.dang("goiraid", this::lenh, () -> Bat.co("raid2"));
		// raid cũ có nhánh đặt chuông của quản trị nằm dưới cùng tên; người thường không chạm tới nó vì quantri.LenhNguoiChoi đưa lệnh của họ thẳng vào đây
		LenhChoi.dang("raid", this::lenh, () -> Bat.co("raid2"));
		Nhip2.moi(20, this::nhip);
		Nhip2.VAO.add(p -> {
			UUID id = p.getUUID();
			MinecraftServer s = p.level().getServer();
			Nhip2.sau(5, () -> {
				ServerPlayer x = s.getPlayerList().getPlayer(id);
				if (x != null && x.isAlive() && lacSan(x)) ve(x);
			});
		});
		Nhip2.RA.add(p -> {
			UUID id = p.getUUID();
			tre.remove(id);
			choVe.remove(id); // còn dấu chỗ cũ trong hồ sơ, lần vào sau tự về
			choVao.remove(id);
			dangDi.remove(id);
			lac.remove(id);
			tangDaChon.remove(id);
			if (loi != null) loi.quen(id);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			loi = null;
			daXong = null;
			treHan = 0;
			tre.clear();
			choVe.clear();
			choVao.clear();
			dangDi.clear();
			lac.clear();
			tangDaChon.clear();
		});
	}

	private void lenh(ServerPlayer p, String[] a) {
		String viec = a.length == 0 ? "" : a[0];
		if (viec.equals("di")) tra(p, true);
		else if (viec.equals("sau")) tra(p, false);
		else if (viec.isEmpty()) So2.moTrang(p, TRANG);
		else if (soTang(viec) > 0) goi(p, soTang(viec));
		else Chu.chat(p, "Gõ /raid để mở trang Raid, thêm số tầng để gọi trận ngay.", ChatFormatting.GRAY);
	}

	private void bam(ServerPlayer p, String nut) {
		switch (nut) {
			case "thap", "cao" -> {
				tangDaChon.put(p.getUUID(), epTang(tangChon(p) + (nut.equals("cao") ? 1 : -1), toiDa(p)));
				So2.moTrang(p, TRANG);
			}
			case "goi" -> goi(p, tangChon(p));
			case "di" -> tra(p, true);
			case "sau" -> tra(p, false);
			case "tre" -> vaoTre(p);
			default -> Khoi2.LOG.debug("[2.0] nut raid la: {}", nut);
		}
	}

	// ---------- Màn và trang ----------
	private int toiDa(ServerPlayer p) {
		return tangToiDa(HoSo.docSo(p, "raid2.tang"), Bat.co("raid2.sau"));
	}

	private int tangChon(ServerPlayer p) {
		return epTang(tangDaChon.getOrDefault(p.getUUID(), TANG_TRAN), toiDa(p));
	}

	private void veTrang(ServerPlayer p, Man m) {
		MinecraftServer s = p.level().getServer();
		MoRaid.Tran t = tranDang(s);
		if (t != null) {
			String dot = t.dot() < 1 ? "đang chuẩn bị" : "đợt " + t.dot() + " trên " + t.soDot();
			m.them(Khoi.the("Đang đánh: tầng " + t.tang() + ", " + dot).mon("minecraft:bell"));
			m.them(Khoi.dong("Trong trận: " + ten(s, t.doi())));
			if (!t.doi().contains(p.getUUID())) {
				if (t == daXong) m.them(Khoi.dong("Trận này đã ngã ngũ, đợi trận sau nhé."));
				else if (duocVaoTre(t)) m.nut("tre", "Vào trận");
				else m.them(Khoi.dong("Trận đã qua nửa số đợt, đợi trận sau nhé."));
			}
		} else if (loi != null) themLoiMoi(p, m, loi);
		else if (Nhip2.tick() < treHan) m.them(Khoi.the("Đội đang dựng sân, đợi một chút.").mon("minecraft:bell"));
		else {
			int toiDa = toiDa(p), tang = tangChon(p);
			m.them(Khoi.the("Tầng sẽ đánh: " + tang + " (đã mở tới tầng " + toiDa + ")").mon("minecraft:bell")
				.nut(new Nut("thap", "Thấp hơn", tang <= 1)).nut(new Nut("cao", "Cao hơn", tang >= toiDa)));
			m.them(Khoi.dong("Ai đang chơi cũng được mời, đồng ý mới đi. Xong trận ai về chỗ cũ người nấy."));
			m.nut("goi", "Gọi trận");
		}
	}

	private Man manMoi(ServerPlayer p) {
		Man m = new Man(MAN_MOI, "Gọi raid");
		if (loi == null) m.them(Khoi.dong("Lời mời này đã đóng. Mở Sổ, trang Raid để xem trận."));
		else themLoiMoi(p, m, loi);
		return m;
	}

	private void themLoiMoi(ServerPlayer p, Man m, LoiMoi l) {
		boolean di = l.dongY.contains(p.getUUID());
		m.them(Khoi.the(l.ai + " gọi raid tầng " + l.tang).mon("minecraft:bell"));
		m.them(Khoi.dong("Còn " + Math.max(0, (l.han - Nhip2.tick()) / 20) + " giây để trả lời. Không bấm thì coi như ở lại."));
		m.them(Khoi.dong(l.dongY.isEmpty() ? "Chưa ai nhận lời." : "Sẽ đi: " + ten(p.level().getServer(), l.dongY)));
		if (di) m.them(Khoi.dong("Bạn đã đồng ý. Cả nhóm trả lời xong hoặc hết giờ là lên đường.").mau("green"));
		m.nut(new Nut("di", "Đồng ý", di)).nut("sau", "Để sau");
	}

	private static String ten(MinecraftServer s, Set<UUID> ai) {
		List<String> co = new ArrayList<>();
		for (UUID id : ai) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null) co.add(p.getGameProfile().name());
		}
		int vang = ai.size() - co.size();
		if (vang > 0) co.add(vang + " người đang vắng");
		return String.join(", ", co);
	}

	private static MoRaid.@Nullable Tran tranDang(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			if (t != null) return t;
		}
		return null;
	}

	// ---------- Mời ----------
	private void goi(ServerPlayer p, int tang) {
		if (!Bat.co("raid2") || p.isSpectator()) return;
		String ban = ban(p);
		if (tranDang(p.level().getServer()) != null) Chu.chat(p, "Đang có một trận. Mở Sổ, trang Raid để xem.", ChatFormatting.YELLOW);
		else if (loi != null) ManHinh.mo(p, MAN_MOI);
		else if (ban != null) Chu.chat(p, "Bạn " + ban + ", xong việc rồi hãy gọi trận.", ChatFormatting.YELLOW);
		else MoRaid.mo.mo(p, epTang(tang, toiDa(p))); // không mở được thì khung trận tự nói lý do
	}

	@Override
	public void moi(@Nullable ServerPlayer nguoiGoi, int tang, Consumer<List<ServerPlayer>> xong) {
		MinecraftServer s = nguoiGoi != null ? nguoiGoi.level().getServer() : Nhip2.server();
		if (s == null || loi != null) {
			Nhip2.sau(1, () -> xong.accept(new ArrayList<>()));
			return;
		}
		LoiMoi l = new LoiMoi(Nhip2.tick());
		l.tang = Math.max(1, tang);
		l.xong = xong;
		if (nguoiGoi != null) l.ai = nguoiGoi.getGameProfile().name();
		loi = l;
		tre.clear();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (p.isSpectator()) continue;
			UUID id = p.getUUID();
			if (ban(p) != null) {
				l.choHoi.add(id);
				Chu.chat(p, l.ai + " gọi raid tầng " + l.tang + ". Bạn đang bận, khi rảnh sẽ được hỏi.", ChatFormatting.GOLD);
			} else if (p == nguoiGoi) {
				l.tra(id, true);
				ManHinh.mo(p, MAN_MOI);
			} else {
				l.hoi(id);
				hoiMot(p, l);
			}
		}
	}

	private static void hoiMot(ServerPlayer p, LoiMoi l) {
		int giay = Math.max(1, (l.han - Nhip2.tick()) / 20);
		p.sendSystemMessage(Chu.hien(l.ai + " gọi raid tầng " + l.tang + ". Trả lời trong " + giay + " giây. ", ChatFormatting.GOLD)
			.append(nutChat("[Đồng ý]", "/goiraid di")).append(" ").append(nutChat("[Để sau]", "/goiraid sau")));
		chuong(p);
		if (p.connection != null) {
			p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(l.ai + " gọi cả nhóm, tầng " + l.tang)));
			p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Gọi raid!").withStyle(ChatFormatting.GOLD)));
		}
		ManHinh.mo(p, MAN_MOI);
	}

	private static MutableComponent nutChat(String chu, String lenh) {
		return Chu.hien(chu, ChatFormatting.AQUA).withStyle(x -> x.withClickEvent(new ClickEvent.RunCommand(lenh)));
	}

	private static void chuong(ServerPlayer p) {
		if (p.connection == null) return;
		p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BELL_BLOCK), SoundSource.PLAYERS,
			p.getX(), p.getY(), p.getZ(), 1, 1, p.getRandom().nextLong()));
	}

	private void tra(ServerPlayer p, boolean di) {
		if (p.isSpectator()) return;
		LoiMoi l = loi;
		if (l == null) {
			if (di) vaoTre(p);
			else Chu.chat(p, "Không có lời mời nào đang chờ.", ChatFormatting.GRAY);
		} else if (di && trongSanDau(p)) {
			Chu.chat(p, "Bạn đang ở trong sân đấu, ra ngoài rồi bấm lại.", ChatFormatting.YELLOW);
		} else {
			boolean cu = (di ? l.dongY : l.tuChoi).contains(p.getUUID());
			l.tra(p.getUUID(), di);
			if (cu) return;
			String cau = p.getGameProfile().name() + (di ? " nhận lời đi raid." : " ở lại lần này.");
			for (ServerPlayer x : p.level().getServer().getPlayerList().getPlayers()) Chu.chat(x, cau, di ? ChatFormatting.GREEN : ChatFormatting.GRAY);
		}
	}

	private void chot(MinecraftServer s, LoiMoi l) {
		loi = null;
		List<ServerPlayer> di = new ArrayList<>();
		for (UUID id : l.dongY) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null && !p.isSpectator()) di.add(p);
		}
		tre.clear();
		if (!di.isEmpty()) tre.addAll(l.choHoi);
		treHan = di.isEmpty() ? 0 : Nhip2.tick() + CHO_TRAN;
		try {
			l.xong.accept(di);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khung raid loi khi nhan danh sach", e);
		}
	}

	// ---------- Vào muộn ----------
	private void vaoTre(ServerPlayer p) {
		if (!Bat.co("raid2") || p.isSpectator()) return;
		UUID id = p.getUUID();
		MoRaid.Tran t = tranDang(p.level().getServer());
		String ban = ban(p);
		if (t == null) Chu.chat(p, Nhip2.tick() < treHan ? "Đội đang dựng sân, đợi một chút rồi bấm lại." : "Không có lời mời nào đang chờ.", ChatFormatting.GRAY);
		else if (t.doi().contains(id)) Chu.chat(p, "Bạn đang ở trong trận rồi.", ChatFormatting.GRAY);
		else if (t == daXong) Chu.chat(p, "Trận này đã ngã ngũ, đợi trận sau nhé.", ChatFormatting.YELLOW);
		else if (!duocVaoTre(t)) Chu.chat(p, "Trận đã qua nửa số đợt, đợi trận sau nhé.", ChatFormatting.YELLOW);
		else if (ban != null) {
			tre.add(id);
			Chu.chat(p, "Bạn " + ban + ", khi rảnh sẽ được hỏi lại.", ChatFormatting.YELLOW);
		} else { // khung trận tự nhận người vừa đặt chân vào sân
			tre.remove(id);
			t.bao(p.getGameProfile().name() + " vào trận muộn.");
			vao(p, t);
		}
	}

	// ---------- Nhịp mỗi giây ----------
	private void nhip(MinecraftServer s) {
		nhipMoi(s);
		nhipTre(s);
		nhipVao(s);
		nhipVe(s);
	}

	private void nhipMoi(MinecraftServer s) {
		LoiMoi l = loi;
		if (l == null) return;
		if (!Bat.co("raid2")) { // tắt giữa chừng: vẫn trả lời khung bằng danh sách rỗng để nó nhả sân
			l.dongY.clear();
			chot(s, l);
			return;
		}
		for (UUID id : List.copyOf(l.choHoi)) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null && !p.isSpectator() && ban(p) == null) {
				l.hoi(id);
				hoiMot(p, l);
			}
		}
		if (l.chot(Nhip2.tick())) chot(s, l);
	}

	private void nhipTre(MinecraftServer s) {
		if (tre.isEmpty()) return;
		MoRaid.Tran t = tranDang(s);
		if (!Bat.co("raid2") || (t == null ? Nhip2.tick() > treHan : !duocVaoTre(t))) {
			tre.clear();
			return;
		}
		if (t == null) return;
		for (UUID id : List.copyOf(tre)) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p == null || t.doi().contains(id)) tre.remove(id);
			else if (!p.isSpectator() && ban(p) == null) {
				tre.remove(id);
				p.sendSystemMessage(Chu.hien("Đội đang đánh raid tầng " + t.tang() + ", bạn vẫn vào kịp. ", ChatFormatting.GOLD).append(nutChat("[Vào trận]", "/goiraid di")));
				chuong(p);
			}
		}
	}

	private void nhipVao(MinecraftServer s) {
		for (var e : List.copyOf(choVao.entrySet())) {
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p != null && sanSang(p, e.getValue())) {
				choVao.remove(e.getKey());
				dua(p, e.getValue());
			}
		}
	}

	private void nhipVe(MinecraftServer s) {
		for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers())) {
			UUID id = p.getUUID();
			Di d = dangDi.get(id);
			if (d != null && Nhip2.tick() - d.luc() < 200) continue;
			if (choVe.contains(id)) {
				if (p.isAlive()) ve(p);
			} else if (!lacSan(p)) lac.remove(id);
			else if (lac.merge(id, 1, Integer::sum) >= 2) ve(p);
		}
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		daXong = t;
		tre.clear();
		boChuyen(t);
	}

	@Override
	public void don(MoRaid.Tran t) {
		boChuyen(t);
		tre.clear();
		daXong = null;
		treHan = 0;
		LoiMoi l = loi; // chỉ có một trận một lúc: trận bỏ giữa lúc mời thì lời mời đóng theo
		loi = null;
		MinecraftServer s = Nhip2.server();
		if (l == null || s == null) return;
		for (UUID id : l.dongY)
			if (s.getPlayerList().getPlayer(id) instanceof ServerPlayer p) Chu.chat(p, "Trận không mở được nên lời mời đã đóng.", ChatFormatting.YELLOW);
	}

	/** Trận đã xong hay đã dọn: không đưa thêm ai vào đó, kể cả người đang đợi nạp chunk. */
	private void boChuyen(MoRaid.Tran t) {
		choVao.values().removeIf(x -> x == t);
		dangDi.values().removeIf(d -> d.tran() == t);
	}

	// ---------- Vào sân ----------
	@Override
	public void vao(ServerPlayer p, MoRaid.Tran t) {
		choVe.remove(p.getUUID());
		lac.remove(p.getUUID());
		if (sanSang(p, t)) dua(p, t);
		else choVao.put(p.getUUID(), t);
	}

	/** Sân dán xong và người ấy đi được. Đã ở trong sân thì không hỏi bận nữa. */
	private static boolean sanSang(ServerPlayer p, MoRaid.Tran t) {
		if (t.san() == null || !t.san().xong() || !p.isAlive() || Guc.dangGuc(p)) return false;
		return p.level() == t.w() || !danhBoss(p) && !roi(p) && !trongSanDau(p);
	}

	private void dua(ServerPlayer p, MoRaid.Tran t) {
		Noi.San san = t.san();
		ServerLevel w = t.w();
		List<Vec3> be = san.be();
		List<Vec3> dung = new ArrayList<>(t.nguoi().stream().filter(x -> x != p).map(ServerPlayer::position).toList());
		dangDi.forEach((id, d) -> {
			if (d.tran() == t && !id.equals(p.getUUID())) dung.add(d.cho()); // bệ đã hứa cho người đang đợi nạp
		});
		Vec3 cho = be.isEmpty() ? san.tam() : be.get(chonBe(be, dung));
		Vec3 tam = san.tam();
		nap(p, w, cho, t, () -> {
			if (p.level() != w) {
				if (!p.isAlive() || Guc.dangGuc(p) || trongSanDau(p)) { // trongSanDau: vừa bấm vào đấu trường của raid cũ trong lúc đợi nạp chunk
					choVao.put(p.getUUID(), t);
					return;
				}
				if (nenGhi(oSan(p))) ghiCho(p, t);
			}
			if (diChuyen(p, w, cho, huong(tam.x - cho.x, tam.z - cho.z), 0)) Chu.chat(p, "Bạn đã vào sân. Đứng cạnh đội và để mắt tới bốn cửa.", ChatFormatting.GREEN);
		});
	}

	// ---------- Về ----------
	@Override
	public void ve(ServerPlayer p) {
		UUID id = p.getUUID();
		choVao.remove(id);
		choVe.remove(id);
		lac.remove(id);
		dangDi.remove(id);
		ChoCu c = docCho(p);
		if (c == null && !oSan(p) || p.hasDisconnected()) return; // còn dấu thì lần vào sau tự về
		if (!p.isAlive()) {
			choVe.add(id);
			return;
		}
		if (Guc.dangGuc(p)) Guc.ep(p, false); // trận xong: dựng dậy rồi mới đưa đi, không bỏ ai nằm lại trong sân sắp dọn
		ServerLevel w = c == null ? null : chieu(p.level().getServer(), c.chieu());
		if (w == null) {
			veGiuong(p);
			return;
		}
		nap(p, w, c.cho(), null, () -> {
			if (!p.isAlive()) {
				choVe.add(id);
				return;
			}
			Vec3 cho = choDung(w, p, c.cho());
			if (cho == null) veGiuong(p);
			else if (diChuyen(p, w, cho, c.huong(), c.nghieng())) {
				xoaCho(p);
				Chu.chat(p, "Bạn đã về lại chỗ cũ.", ChatFormatting.GREEN);
			}
		});
	}

	private boolean lacSan(ServerPlayer p) {
		UUID id = p.getUUID();
		return nenTuVe(docCho(p) != null, oSan(p), MoRaid.cua.apply(id) != null, choVao.containsKey(id));
	}

	/** Không còn chỗ cũ để về: giường, mất giường thì điểm sinh chung. */
	private static void veGiuong(ServerPlayer p) {
		p.stopRiding();
		TeleportTransition d = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
		if (p.teleport(d) == null) return;
		p.resetFallDistance();
		xoaCho(p);
		Chu.chat(p, "Không về được chỗ cũ, bạn được đưa về giường hoặc điểm sinh.", ChatFormatting.YELLOW);
	}

	// ---------- Đụng game ----------
	private static void ghiCho(ServerPlayer p, MoRaid.Tran t) {
		HoSo.ghiThuc(p, "raid.ve.x", p.getX());
		HoSo.ghiThuc(p, "raid.ve.y", p.getY());
		HoSo.ghiThuc(p, "raid.ve.z", p.getZ());
		HoSo.ghiThuc(p, "raid.ve.huong", p.getYRot());
		HoSo.ghiThuc(p, "raid.ve.nghieng", p.getXRot());
		HoSo.ghiChu(p, "raid.ve.chieu", p.level().dimension().identifier().toString());
		HoSo.ghiChu(p, "raid.ve.ma", t.id().toString());
	}

	private static @Nullable ChoCu docCho(ServerPlayer p) {
		String chieu = HoSo.docChu(p, "raid.ve.chieu");
		if (chieu.isEmpty()) return null;
		Vec3 cho = new Vec3(HoSo.docThuc(p, "raid.ve.x"), HoSo.docThuc(p, "raid.ve.y"), HoSo.docThuc(p, "raid.ve.z"));
		return new ChoCu(chieu, cho, (float) HoSo.docThuc(p, "raid.ve.huong"), (float) HoSo.docThuc(p, "raid.ve.nghieng"));
	}

	private static void xoaCho(ServerPlayer p) {
		if (HoSo.docChu(p, "raid.ve.chieu").isEmpty()) return;
		HoSo.ghiChu(p, "raid.ve.chieu", "");
		HoSo.ghiChu(p, "raid.ve.ma", "");
	}

	private static boolean oSan(ServerPlayer p) {
		return p.level().dimension().identifier().toString().equals(CHIEU_SAN);
	}

	/**
	 * Sân đấu nào cũng tính, kể cả đấu trường của raid cũ. Người ở đó còn được raid cũ đưa về chỗ cũ sau trận: đi thẳng sang đây thì chỗ cũ ghi nhầm
	 * thành sàn đấu trường, và lượt đưa về của raid cũ kéo họ ra khỏi trận này. Chưa có đấu trường hay công tắc của nó tắt thì chỉ còn chiều sân.
	 */
	private static boolean trongSanDau(ServerPlayer p) {
		if (oSan(p)) return true;
		try {
			BlockPos tam = dqraid.RaidApi.tamDauTruong();
			return tam != null && p.level() == dqraid.RaidApi.theGioiDauTruong(p.level().getServer()) && trongDauTruong(p.position(), tam);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong hoi duoc dau truong", e);
			return false;
		}
	}

	private static boolean roi(ServerPlayer p) {
		return dangRoi(p.onGround(), p.fallDistance, p.getAbilities().flying, p.isFallFlying());
	}

	private static boolean danhBoss(ServerPlayer p) {
		try {
			return dqraid.RaidApi.coTranGan(p.level(), p.blockPosition());
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong hoi duoc raid cu", e);
			return false;
		}
	}

	private static @Nullable String ban(ServerPlayer p) {
		if (!p.isAlive()) return "chưa hồi sinh";
		return lyDoBan(trongSanDau(p), danhBoss(p), Guc.dangGuc(p), p.isPassenger(), roi(p));
	}

	private static @Nullable ServerLevel chieu(MinecraftServer s, String ma) {
		Identifier id = Identifier.tryParse(ma);
		return id == null ? null : s.getLevel(ResourceKey.create(Registries.DIMENSION, id));
	}

	/** Chunk đích chưa nạp thì nạp ở luồng nền rồi mới đi, không bắt game đợi đĩa. */
	private void nap(ServerPlayer p, ServerLevel w, Vec3 cho, MoRaid.@Nullable Tran tran, Runnable di) {
		UUID id = p.getUUID();
		Object dau = new Object();
		dangDi.put(id, new Di(dau, Nhip2.tick(), tran, cho));
		Runnable an = () -> {
			Di d = dangDi.get(id);
			if (d == null || d.dau() != dau) return;
			dangDi.remove(id);
			if (p.isRemoved() || p.hasDisconnected()) return;
			try {
				di.run();
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi khi dua nguoi di raid", e);
			}
		};
		int cx = Mth.floor(cho.x) >> 4, cz = Mth.floor(cho.z) >> 4;
		if (w.getChunkSource().getChunkNow(cx, cz) != null) an.run();
		else w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, new ChunkPos(cx, cz), 1).thenRunAsync(an, w.getServer());
	}

	private static boolean diChuyen(ServerPlayer p, ServerLevel w, Vec3 cho, float huong, float nghieng) {
		if (p.isSleeping()) p.stopSleeping();
		p.stopRiding();
		boolean toi = p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), huong, nghieng, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		return toi && p.level() == w;
	}

	/**
	 * Dưới chỗ này trong SAU_ROI khối không có gì đỡ: sàn đã bị phá lúc người ấy đi vắng, trả về đó là rơi (trần xây tới y 1023).
	 * Hỏi va chạm không kèm người: giàn giáo chỉ đỡ ai đang ở cao hơn nó, mà lúc này người ấy còn ở sân, thấp hơn nhiều.
	 */
	private static boolean matSan(ServerLevel w, ServerPlayer p, EntityDimensions co, Vec3 v) {
		if (p.getAbilities().flying) return false;
		var cot = co.makeBoundingBox(v).deflate(1e-7).expandTowards(0, -SAU_ROI, 0);
		return w.noCollision(cot) && w.getBlockStates(new AABB(BlockPos.containing(v)).deflate(0.1).expandTowards(0, -SAU_ROI, 0)).noneMatch(s -> s.is(BlockTags.CLIMBABLE) || s.is(Blocks.POWDER_SNOW) || s.getFluidState().is(FluidTags.WATER));
	}

	/** Đúng chỗ cũ nếu còn lọt; bị xây đè, ngập dung nham hay mất sàn thì tìm chỗ có sàn gần nhất trong 4 khối, rồi tới tầng ngay dưới. */
	private static @Nullable Vec3 choDung(ServerLevel w, ServerPlayer p, Vec3 cu) {
		EntityDimensions co = p.getDimensions(Pose.STANDING);
		if (lot(w, p, co, cu) && !matSan(w, p, co, cu)) return cu;
		BlockPos goc = BlockPos.containing(cu);
		for (int r = 0; r <= 4; r++) for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
			if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
			BlockPos o = goc.offset(dx, dy, dz);
			if (coSan(w, p, co, o)) return Vec3.atBottomCenterOf(o);
		}
		for (BlockPos o = goc; goc.getY() - o.getY() <= SAU_TIM && lot(w, p, co, Vec3.atBottomCenterOf(o)); o = o.below()) if (coSan(w, p, co, o)) return Vec3.atBottomCenterOf(o);
		return null;
	}

	private static boolean coSan(ServerLevel w, ServerPlayer p, EntityDimensions co, BlockPos o) {
		var san = w.getBlockState(o.below());
		return !san.getCollisionShape(w, o.below()).isEmpty() && san.getFluidState().isEmpty() && w.getFluidState(o).isEmpty() && lot(w, p, co, Vec3.atBottomCenterOf(o));
	}

	private static boolean lot(ServerLevel w, ServerPlayer p, EntityDimensions co, Vec3 v) {
		BlockPos o = BlockPos.containing(v);
		return !w.getBlockState(o).is(Blocks.LAVA) && !w.getBlockState(o.above()).is(Blocks.LAVA) && w.noCollision(p, co.makeBoundingBox(v).deflate(1e-7));
	}
}
