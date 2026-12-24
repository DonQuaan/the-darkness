package dqboss;

import com.google.gson.JsonElement;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Nghi thức gọi boss: đặt Obsidian Khóc đúng nơi, ngồi xuống, cầm vật dẫn, chuột phải hai lần. */
final class NghiThuc {
	private static final int XAC_NHAN = 160;
	private static final int CHO = 100;

	private record Hoi(LoaiBoss loai, BlockPos o, int luc) {}

	private static final class Hen {
		final LoaiBoss loai;
		final ServerLevel w;
		final BlockPos o;
		final Vec3 cho;
		final UUID ai;
		int t;

		Hen(LoaiBoss loai, ServerLevel w, BlockPos o, Vec3 cho, UUID ai) {
			this.loai = loai;
			this.w = w;
			this.o = o;
			this.cho = cho;
			this.ai = ai;
		}
	}

	private static final Map<UUID, Hoi> hoi = new HashMap<>();
	private static final List<Hen> hen = new ArrayList<>();
	/** Tick lần cuối chạm bàn gọi: chặn luôn cú dùng vật cầm tay mà máy người chơi gửi kèm. */
	private static final Map<UUID, Integer> vuaCham = new HashMap<>();

	private NghiThuc() {}

	static void quen() {
		hoi.clear();
		hen.clear();
		vuaCham.clear();
	}

	static int soHen() {
		return hen.size();
	}

	// ---------- Chạm khối ----------
	static InteractionResult chamKhoi(Player nguoi, Level level, InteractionHand tay, BlockHitResult h) {
		if (!(nguoi instanceof ServerPlayer p) || !p.isShiftKeyDown() || !level.getBlockState(h.getBlockPos()).is(Blocks.CRYING_OBSIDIAN) || p.isSpectator()) return InteractionResult.PASS;
		ServerLevel w = p.level();
		int nay = w.getServer().getTickCount();
		if (tay == InteractionHand.OFF_HAND) return nay - vuaCham.getOrDefault(p.getUUID(), -99) <= 2 ? InteractionResult.FAIL : InteractionResult.PASS;
		LoaiBoss l = null;
		for (LoaiBoss x : LoaiBoss.values()) if (p.getMainHandItem().is(x.camTay) && CauHinh.cua(x).bat()) l = x;
		if (l == null) return InteractionResult.PASS;
		vuaCham.put(p.getUUID(), nay);
		bam(p, w, h.getBlockPos().immutable(), l, nay);
		p.containerMenu.sendAllDataToRemote(); // máy người chơi có thể đã đoán là món đồ bị dùng mất
		return InteractionResult.FAIL;
	}

	static InteractionResult dungDo(Player nguoi, Level level) {
		if (vuaCham.isEmpty() || !(nguoi instanceof ServerPlayer p)) return InteractionResult.PASS;
		Integer luc = vuaCham.get(p.getUUID());
		return luc != null && p.level().getServer().getTickCount() - luc <= 3 ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** Trả lý do không gọi được, null nếu mọi thứ sẵn sàng. */
	static @Nullable String kiem(ServerPlayer p, ServerLevel w, BlockPos o, LoaiBoss l) {
		if (w.getDifficulty() == Difficulty.PEACEFUL) return "Thế giới đang ở chế độ Yên bình, boss không thèm ra.";
		String noi = l.noi.loi(w, o.above());
		if (noi != null) return "Sai chỗ rồi: " + noi + ".";
		String nha = DiaDiem.ganNha(w, o, CauHinh.tranhNghiThuc);
		if (nha != null) return "Không gọi ở đây được: " + nha + ". Đi xa ra một chút, boss không biết giữ gìn nhà cửa đâu.";
		if (SoTran.dang.values().stream().filter(t -> !t.raid).count() + hen.size() >= CauHinh.toiDaTran) return "Đang có " + CauHinh.toiDaTran + " trận đánh boss rồi, chờ bớt một trận đã.";
		for (Tran t : SoTran.dang.values()) if (t.w == w && t.nha.distanceTo(Vec3.atCenterOf(o)) < 96) return "Gần đây đang có " + t.loai.ten + ", xử nó xong đã.";
		for (Hen x : hen) if (x.w == w && x.o.closerThan(o, 96)) return "Gần đây đang có nghi thức khác.";
		String thieu = thieu(nguoiGop(p, w, o), l);
		return thieu == null ? null : "Còn thiếu lễ vật: " + thieu + ".";
	}

	/** Những túi được tính lễ vật: người gọi trước, rồi (nếu bật góp chung) bạn đang ngồi Shift trong 8 khối quanh bàn, gần trước. */
	private static List<ServerPlayer> nguoiGop(ServerPlayer p, ServerLevel w, BlockPos o) {
		List<ServerPlayer> ra = new ArrayList<>();
		ra.add(p);
		if (!CongTac.bat("g10.gopchung")) return ra;
		Vec3 ban = Vec3.atCenterOf(o);
		w.players().stream().filter(x -> x != p && x.isShiftKeyDown() && Tran.hopLe(x) && x.position().distanceTo(ban) <= 8)
			.sorted(java.util.Comparator.comparingDouble((ServerPlayer x) -> x.position().distanceTo(ban))).forEach(ra::add);
		return ra;
	}

	private static @Nullable String thieu(List<ServerPlayer> ds, LoaiBoss l) {
		if (ds.getFirst().isCreative()) return null;
		StringBuilder b = new StringBuilder();
		if (dem(ds, l.camTay) < 1) b.append("1 ").append(SachBoss.tenMon(l.camTay));
		for (LoaiBoss.LeVat v : l.leVat) {
			int co = dem(ds, v.mon());
			if (co < v.so()) b.append(b.isEmpty() ? "" : ", ").append(v.so() - co).append(' ').append(SachBoss.tenMon(v.mon()));
		}
		return b.isEmpty() ? null : b.toString();
	}

	private static void bam(ServerPlayer p, ServerLevel w, BlockPos o, LoaiBoss l, int nay) {
		String loi = kiem(p, w, o, l);
		if (loi != null) {
			hoi.remove(p.getUUID());
			noi(p, loi, ChatFormatting.RED);
			Ve.am(w, Vec3.atCenterOf(o), SoundEvents.FIRE_EXTINGUISH, 0.6, 0.8);
			return;
		}
		Hoi h = hoi.get(p.getUUID());
		if (h == null || h.loai != l || !h.o.equals(o) || nay - h.luc > XAC_NHAN) {
			hoi.put(p.getUUID(), new Hoi(l, o, nay));
			noi(p, "Bạn sắp gọi " + l.ten + " (" + (int) CauHinh.cua(l).mau() + " máu). Lễ vật sẽ mất: " + SachBoss.leVat(l) + ". Chuột phải lần nữa trong 8 giây nếu đã sẵn sàng.", ChatFormatting.YELLOW);
			if (CongTac.bat("g10.gopchung")) noi(p, "Bạn bè ngồi (Shift) quanh bàn 8 khối thì góp chung. Boss bỏ đi thì ai góp gì nhận lại nấy.", ChatFormatting.GRAY);
			int con = BossApi.conNgayQuaDu(l.ma, p.getUUID(), w.getServer());
			if (con > 0) noi(p, "Còn " + con + " ngày game nữa bạn mới có quà đủ của boss này. Dìu bạn hạ lần đầu thì có ngay.", ChatFormatting.GRAY);
			Ve.am(w, Vec3.atCenterOf(o), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1, 0.8);
			Ve.vong(w, Ve.bui(l.rgb, 1.4), Vec3.atCenterOf(o).add(0, 0.6, 0), 1);
			return;
		}
		hoi.remove(p.getUUID());
		Vec3 cho = DiaDiem.quanh(w, l, Vec3.atBottomCenterOf(o.above()), 3, 8, 60);
		if (cho == null) {
			noi(p, "Chỗ này chật quá, " + l.ten + " không chui vừa. Tìm chỗ rộng hơn nhé.", ChatFormatting.RED);
			return;
		}
		hen.add(new Hen(l, w, o, cho, p.getUUID()));
		for (ServerPlayer x : w.players()) if (x.blockPosition().closerThan(o, 48)) noi(x, l.ten + " sẽ xuất hiện sau 5 giây. Chuẩn bị đi!", ChatFormatting.GOLD);
	}

	private static void noi(ServerPlayer p, String s, ChatFormatting mau) {
		p.sendSystemMessage(DqBoss.hien(s, mau), false);
	}

	// ---------- Đếm ngược ----------
	static void tick(MinecraftServer s) {
		if (!vuaCham.isEmpty() && s.getTickCount() % 200 == 0) {
			vuaCham.values().removeIf(l -> s.getTickCount() - l > 20);
			hoi.values().removeIf(h -> s.getTickCount() - h.luc > XAC_NHAN);
		}
		if (hen.isEmpty()) return;
		for (Iterator<Hen> i = hen.iterator(); i.hasNext();) if (!nhip(i.next(), s)) i.remove();
	}

	private static boolean nhip(Hen h, MinecraftServer s) {
		ServerPlayer p = s.getPlayerList().getPlayer(h.ai);
		if (p == null) for (ServerPlayer x : h.w.players()) if (x.getUUID().equals(h.ai)) p = x;
		Vec3 ban = Vec3.atCenterOf(h.o).add(0, 0.6, 0);
		if (h.t % 4 == 0) {
			Ve.duong(h.w, Ve.bui(h.loai.rgb, 1.2), ban, h.cho.add(0, 1, 0), 0.7);
			Ve.vong(h.w, Ve.bui(h.loai.rgb, 2), h.cho, 2.4 * (1 - 0.7 * h.t / CHO));
			Ve.hat(h.w, ParticleTypes.PORTAL, h.cho.add(0, 1, 0), 14, 0.6, 0.6);
		}
		if (h.t % 20 == 0) {
			Ve.am(h.w, h.cho, SoundEvents.WARDEN_HEARTBEAT, 3, 0.6 + 0.12 * h.t / 20);
			for (ServerPlayer x : h.w.players()) if (x.position().distanceTo(h.cho) < 64) x.sendOverlayMessage(net.minecraft.network.chat.Component.literal(h.loai.ten + ": " + (CHO - h.t) / 20 + " giây").withColor(h.loai.rgb));
		}
		if (++h.t < CHO) return true;
		if (p == null || p.level() != h.w || !Tran.hopLe(p) && !p.isCreative() || p.position().distanceTo(ban) > 48) {
			if (p != null) noi(p, "Nghi thức bị huỷ vì người gọi bỏ đi. Lễ vật vẫn còn nguyên.", ChatFormatting.GRAY);
			return false;
		}
		List<ServerPlayer> ds = nguoiGop(p, h.w, h.o);
		String thieu = thieu(ds, h.loai);
		if (thieu != null) {
			noi(p, "Nghi thức bị huỷ: thiếu " + thieu + ".", ChatFormatting.RED);
			return false;
		}
		if (!DiaDiem.duCho(h.w, h.loai, h.cho)) {
			noi(p, "Nghi thức bị huỷ: chỗ boss đứng vừa bị chặn. Lễ vật vẫn còn nguyên.", ChatFormatting.RED);
			return false;
		}
		Tran t = DqBoss.goi(h.loai, h.w, h.cho);
		if (t == null) {
			noi(p, "Nghi thức hỏng, lễ vật vẫn còn nguyên. Thử lại chỗ khác nhé.", ChatFormatting.RED);
			return false;
		}
		Map<ServerPlayer, List<ItemStack>> lay = tru(ds, h.loai);
		if (CongTac.bat("g10")) {
			lay.forEach((x, mon) -> {
				List<JsonElement> mat = mon.stream().map(SoTran::ghiMon).toList();
				t.leVat.put(x.getUUID(), mat);
				SoTran.daLayLeVat(x.getUUID(), mat);
			});
			SoTran.luu();
		}
		ServerPlayer chu = p;
		lay.forEach((x, mon) -> {
			if (x != chu) noi(x, "Bạn đã góp " + mon.stream().map(m -> m.getCount() + " " + SachBoss.tenMon(m.getItem())).collect(java.util.stream.Collectors.joining(", ")) + " để gọi " + h.loai.ten + ".", ChatFormatting.GRAY);
		});
		return false;
	}

	// ---------- Lễ vật ----------
	/** Chỉ tính món trơn: đồ đã đặt tên hay của mod khác dựng trên cùng vật phẩm thì không đụng tới. */
	private static boolean laMon(ItemStack s, Item i) {
		return s.is(i) && s.getComponentsPatch().isEmpty();
	}

	private static int dem(List<ServerPlayer> ds, Item i) {
		int n = 0;
		for (ServerPlayer p : ds) {
			Inventory v = p.getInventory();
			for (int k = 0; k < v.getContainerSize(); k++) if (laMon(v.getItem(k), i)) n += v.getItem(k).getCount();
		}
		return n;
	}

	/** Lấy đúng số cần, trừ người đứng đầu danh sách trước. Trả về ai đã mất những gì. */
	private static Map<ServerPlayer, List<ItemStack>> tru(List<ServerPlayer> ds, LoaiBoss l) {
		Map<ServerPlayer, List<ItemStack>> lay = new LinkedHashMap<>();
		if (ds.getFirst().isCreative()) return lay;
		bot(ds, l.camTay, 1, lay);
		for (LoaiBoss.LeVat v : l.leVat) bot(ds, v.mon(), v.so(), lay);
		lay.keySet().forEach(p -> p.containerMenu.broadcastChanges());
		return lay;
	}

	private static void bot(List<ServerPlayer> ds, Item i, int so, Map<ServerPlayer, List<ItemStack>> lay) {
		for (ServerPlayer p : ds) {
			Inventory v = p.getInventory();
			for (int k = 0; k < v.getContainerSize() && so > 0; k++) {
				ItemStack s = v.getItem(k);
				if (!laMon(s, i)) continue;
				int n = Math.min(so, s.getCount());
				lay.computeIfAbsent(p, x -> new ArrayList<>()).add(s.copyWithCount(n));
				s.shrink(n);
				so -= n;
			}
		}
	}
}
