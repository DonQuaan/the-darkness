package dq2nen;

import dqchung.DemMs;
import dqchung.Ngay;
import dqchung.SuKien;
import dqquai.XepHang;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Một chỗ nghe sự kiện cho toàn bộ cơ chế: game chỉ có một lần đăng ký mỗi loại, rồi chia cho từng cơ chế đang bật.
 * Hệ lớn (dq2boss, dq2raid...) cũng dùng được các danh sách này; tự bắt lỗi của mình.
 */
public final class Nhip2 {
	public interface Nguoi { void chay(ServerPlayer p); }
	public interface HaQuai { void chay(ServerPlayer p, LivingEntity e, DamageSource s); }
	public interface Don { void chay(ServerPlayer p, LivingEntity doi, DamageSource s, float st); }
	public interface PhaKhoi { void chay(ServerPlayer p, BlockPos o, BlockState cu); }
	public interface DungKhoi { InteractionResult chay(ServerPlayer p, InteractionHand tay, BlockHitResult o); }
	public interface DungMon { InteractionResult chay(ServerPlayer p, InteractionHand tay, ItemStack mon); }
	public interface NgayMoi { void chay(MinecraftServer s, long ngay); }
	public interface BossHa { void chay(MinecraftServer s, String ma, Set<UUID> duCong, Set<UUID> lanDau, boolean trongRaid); }
	public interface RaidThang { void chay(MinecraftServer s, Set<UUID> ai); }
	public interface Server { void chay(MinecraftServer s); }

	record Nhip(int cach, int lech, Server viec) {}
	record NhipNguoi(int cach, Nguoi viec) {}

	static final List<Nhip> NHIP = new ArrayList<>();
	static final List<NhipNguoi> NGUOI = new ArrayList<>();
	public static final List<Nguoi> VAO = new ArrayList<>();
	public static final List<Nguoi> RA = new ArrayList<>();
	public static final List<Nguoi> HOI_SINH = new ArrayList<>();
	public static final List<Nguoi> CHET = new ArrayList<>();
	/**
	 * Người chơi (hoặc thú của họ) hạ một con quái thật; luật lọc ở duocTinh: quái thù địch hoặc quái, boss của mod, không tính thú nuôi, thú hiền,
	 * dân làng, giá treo giáp, con của lồng sinh quái và của máy farm. Cần mọi cái chết thì tự nghe ServerLivingEntityEvents.AFTER_DEATH.
	 */
	public static final List<HaQuai> HA_QUAI = new ArrayList<>();
	/** st: số TRƯỚC giáp và trước LopDon, cùng đơn vị với GayDon.don và GayDon.goc. Cần máu mất thật (hút máu) thì hỏi vuaMat(doi). */
	public static final List<Don> DANH_TRUNG = new ArrayList<>();
	/** st: máu người chơi mất THẬT, gồm máu hấp thụ; 0 khi đỡ trọn. Số trước giáp thì hỏi truocGiap(p). */
	public static final List<Don> BI_DANH = new ArrayList<>();
	public static final List<PhaKhoi> PHA_KHOI = new ArrayList<>();
	public static final List<DungKhoi> DUNG_KHOI = new ArrayList<>();
	public static final List<DungMon> DUNG_MON = new ArrayList<>();
	public static final List<NgayMoi> NGAY_MOI = new ArrayList<>();
	public static final List<BossHa> BOSS_HA = new ArrayList<>();
	public static final List<RaidThang> RAID_THANG = new ArrayList<>();
	private static MinecraftServer server;
	private static int tick;
	/** Ngày game chơi đơn thấy ở tick trước; MIN_VALUE: chưa thấy ngày nào của thế giới này. */
	private static long ngay = Long.MIN_VALUE;

	private Nhip2() {}

	private record Hen(int luc, Runnable viec) {}

	private static final List<Hen> HEN = new ArrayList<>();
	private static final java.util.Map<UUID, Integer> DANH_LUC = new java.util.HashMap<>();

	/** Máu (gồm máu hấp thụ) của một thực thể lúc đòn bắt đầu. Khớp theo thực thể, không theo nguồn: MCEndgame thay nguồn giữa chừng. */
	record Truoc(Object ai, float mau) {}
	/** Đòn vừa báo ở AFTER_DAMAGE. */
	private record Do(LivingEntity ai, float mat, float truocGiap) {}

	/** Các đòn đang tính dở, đòn lồng trong đòn nằm trên. Xoá cuối tick vì đòn chết hoặc bị huỷ không tới AFTER_DAMAGE. */
	private static final List<Truoc> TRUOC = new ArrayList<>();
	private static Do vua;
	private static int longDon;

	/** Lấy máu trước đòn của đúng thực thể này và bỏ mọi mục nằm trên nó; NaN khi không có. */
	static float layTruoc(List<Truoc> ds, Object ai) {
		for (int i = ds.size() - 1; i >= 0; i--) if (ds.get(i).ai == ai) {
			float mau = ds.get(i).mau;
			ds.subList(i, ds.size()).clear();
			return mau;
		}
		return Float.NaN;
	}

	/** Máu mất thật. Không đo được thì lấy số trước giáp; sau đòn máu lại nhiều hơn (vật tổ, gục được cứu) thì coi như mất hết phần đang có. */
	static float mat(float truoc, float sau, float truocGiap) {
		if (Float.isNaN(truoc)) return truocGiap;
		return sau > truoc ? Math.max(0, Math.min(truocGiap, truoc)) : truoc - sau;
	}

	/** Máu nan mất thật (sau giáp, kháng, LopDon; gồm máu hấp thụ) ở đòn vừa trúng trong tick này; -1 khi không có. Gọi trong móc của DANH_TRUNG, BI_DANH, AFTER_DAMAGE. */
	public static float vuaMat(LivingEntity nan) {
		return vua != null && vua.ai == nan ? vua.mat : -1;
	}

	/** Số trước giáp và trước LopDon của chính đòn ấy (đơn vị mà GayDon.don nhận); -1 khi không có. */
	public static float truocGiap(LivingEntity nan) {
		return vua != null && vua.ai == nan ? vua.truocGiap : -1;
	}

	/** Chạy một lần sau tick nhịp (ít nhất 1). Bỏ khi đóng server; việc tự kiểm người, con quái còn đó không. Dùng cho chiêu nổ chậm, hết hiệu lực. */
	public static void sau(int cho, Runnable viec) {
		HEN.add(new Hen(tick + Math.max(1, cho), viec));
	}

	/** Lặp mỗi cach tick, i từ 0; viec trả false thì thôi, hoặc sau lan lần. */
	public static void lap(int cach, int lan, java.util.function.IntPredicate viec) {
		lap(cach, 0, lan, viec);
	}

	private static void lap(int cach, int i, int lan, java.util.function.IntPredicate viec) {
		if (i < lan) sau(cach, () -> {
			if (viec.test(i)) lap(cach, i + 1, lan, viec);
		});
	}

	/** "Ngoài giao chiến": đã yên chừng này tick. */
	private static final int YEN = 600;

	/** Bỏ các mục đã quá YEN: từ đó trả lời nào cũng là "ngoài giao chiến". */
	static void boCu(java.util.Map<UUID, Integer> luc, int nay) {
		luc.values().removeIf(l -> nay - l > YEN);
	}

	/** Con này chết thì có tính là hạ quái không (HA_QUAI). */
	public static boolean duocTinh(LivingEntity e) {
		return !(e instanceof Player) && duocTinh(e instanceof Enemy, e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerReference() != null, e.level().dimension() == CHIEU_SAN, e.entityTags());
	}

	private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> CHIEU_SAN = net.minecraft.resources.ResourceKey.create(
		net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.Identifier.fromNamespaceAndPath("thapdem", "san"));

	/**
	 * Phần thuần. Quái của trận raid 2.0 đang ở sân đấu luôn tính (số con có hạn, kể cả con do quái khác gọi ra). Ngoài sân thì thẻ "dq2raid" không nói lên
	 * điều đó: công trình, tổ quái, nết gọi bầy cũng gắn nó để giữ suất. Khi ấy con có chủ, con của máy farm, con mang thẻ "quantri.spawner" (lồng sinh quái,
	 * quái được gọi hay tách ra) thì không; còn lại phải là quái thù địch, hoặc mang thẻ loài 2.0, boss, raid (thân của chúng có thể là thú hiền).
	 */
	static boolean duocTinh(boolean thuDich, boolean coChu, boolean trongSan, java.util.Collection<String> the) {
		boolean tinh = thuDich;
		for (String t : the) {
			if (trongSan && t.equals("dq2raid")) return true;
			if (t.equals("dq2raid") || t.startsWith("dq2.quai.") || t.startsWith("dqboss") || t.startsWith("dqraid")) tinh = true;
		}
		if (!tinh || coChu) return false;
		for (String t : the) if (t.equals("quantri.spawner") || t.startsWith("dqmay.")) return false;
		return true;
	}

	/** Số tick từ lần cuối người này đánh hoặc bị quái đánh, thoát ra vào lại vẫn đếm tiếp; rất lớn khi chưa đánh lần nào. "Ngoài giao chiến" là từ 600 (30 giây). */
	public static int tuGiaoChien(ServerPlayer p) {
		Integer l = DANH_LUC.get(p.getUUID());
		return l == null ? Integer.MAX_VALUE : tick - l;
	}

	/** Mỗi cach tick một lần (từ 1), các việc cùng nhịp được rải ra để không dồn vào một tick. */
	public static void moi(int cach, Server v) {
		NHIP.add(new Nhip(Math.max(1, cach), NHIP.size() * 7 % Math.max(1, cach), v));
	}

	/** Mỗi cach tick một lần cho từng người, lệch nhau theo người. */
	public static void moiNguoi(int cach, Nguoi v) {
		NGUOI.add(new NhipNguoi(Math.max(1, cach), v));
	}

	/** Số tick từ lúc mở server; không lùi. */
	public static int tick() {
		return tick;
	}

	public static MinecraftServer server() {
		return server;
	}

	static void dangKy() {
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			server = s;
			tick++;
			TRUOC.clear();
			vua = null;
			thu(() -> canhNgay(s));
			thu(() -> SoTG.nhip(s));
			thu(() -> Qua2.nhip(s));
			try (var d = DemMs.do_("dq2")) {
				if (!HEN.isEmpty()) {
					List<Hen> toi = new ArrayList<>();
					HEN.removeIf(h -> h.luc <= tick && toi.add(h));
					for (Hen h : toi) thu(h.viec);
				}
				for (Nhip n : NHIP) if (tick % n.cach == n.lech) thu(() -> n.viec.chay(s));
				if (!NGUOI.isEmpty()) for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers())) {
					int lech = Math.floorMod(p.getId(), 1000);
					for (NhipNguoi n : NGUOI) if ((tick + lech) % n.cach == 0) thu(() -> n.viec.chay(p));
				}
			}
			thu(KhoiTam::cuoiNhip);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			server = null;
			HEN.clear();
			DANH_LUC.clear();
			TRUOC.clear();
			vua = null;
			tick = 0;
			ngay = Long.MIN_VALUE;
		});
		moi(1200, s -> boCu(DANH_LUC, tick));
		ServerPlayerEvents.JOIN.register(p -> VAO.forEach(f -> thu(() -> f.chay(p))));
		ServerPlayerEvents.LEAVE.register(p -> {
			RA.forEach(f -> thu(() -> f.chay(p)));
			KhungCoChe.quenHet(p.getUUID()); // sau các móc ra, để chúng còn đọc được trí nhớ tạm. DANH_LUC giữ lại: thoát ra vào lại không phải là đã yên
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, p, conSong) -> {
			if (!conSong) HOI_SINH.forEach(f -> thu(() -> f.chay(p)));
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> {
			if (e instanceof ServerPlayer p) CHET.forEach(f -> thu(() -> f.chay(p)));
			else if (!(e instanceof Player) && nguoi(s) instanceof ServerPlayer p) {
				// nhát kết liễu không phát AFTER_DAMAGE; giết gà bò thì không tính là giao chiến
				if (e instanceof Enemy || e instanceof Mob m && m.getTarget() != null) DANH_LUC.put(p.getUUID(), tick);
				if (duocTinh(e)) HA_QUAI.forEach(f -> thu(() -> f.chay(p, e, s)));
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			TRUOC.add(new Truoc(e, e.getHealth() + e.getAbsorptionAmount()));
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			float mat = mat(layTruoc(TRUOC, e), e.getHealth() + e.getAbsorptionAmount(), nhan);
			Do cu = vua;
			vua = new Do(e, mat, nhan);
			longDon++;
			try {
				if (e instanceof ServerPlayer p) {
					if (s.getEntity() instanceof LivingEntity k && !(k instanceof Player)) {
						DANH_LUC.put(p.getUUID(), tick);
						BI_DANH.forEach(f -> thu(() -> f.chay(p, k, s, mat)));
					}
				} else if (nguoi(s) instanceof ServerPlayer p) {
					DANH_LUC.put(p.getUUID(), tick);
					if (!GayDon.dang()) DANH_TRUNG.forEach(f -> thu(() -> f.chay(p, e, s, nhan)));
				}
			} finally {
				if (--longDon > 0) vua = cu; // đòn lồng xong thì trả lại số của đòn ngoài
			}
		});
		PlayerBlockBreakEvents.AFTER.register((w, ai, o, khoi, be) -> {
			if (ai instanceof ServerPlayer p) PHA_KHOI.forEach(f -> thu(() -> f.chay(p, o, khoi)));
		});
		UseBlockCallback.EVENT.register((ai, w, tay, o) -> {
			if (ai instanceof ServerPlayer p && !p.isSpectator()) for (DungKhoi f : DUNG_KHOI) {
				InteractionResult[] r = {InteractionResult.PASS};
				thu(() -> r[0] = f.chay(p, tay, o));
				if (r[0] != InteractionResult.PASS) return r[0];
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((ai, w, tay) -> {
			if (ai instanceof ServerPlayer p && !p.isSpectator()) for (DungMon f : DUNG_MON) {
				InteractionResult[] r = {InteractionResult.PASS};
				thu(() -> r[0] = f.chay(p, tay, p.getItemInHand(tay)));
				if (r[0] != InteractionResult.PASS) return r[0];
			}
			return InteractionResult.PASS;
		});
		SuKien.ngheSangNgay(n -> NGAY_MOI.forEach(f -> thu(() -> f.chay(server, n))));
		SuKien.ngheBossHa((ma, duCong, lanDau, trongRaid) -> BOSS_HA.forEach(f -> thu(() -> f.chay(server, ma, duCong, lanDau, trongRaid))));
		SuKien.ngheRaidThang(ai -> RAID_THANG.forEach(f -> thu(() -> f.chay(server, ai))));
	}

	/**
	 * Chơi đơn: entrypoint server không chạy nên không ai gọi Ngay.tick, người nghe NGAY_MOI được báo từ đây. Không gọi Ngay.tick vì nó đánh thức cả người
	 * nghe 1.5. Server riêng đã có đường SuKien.ngheSangNgay nên thôi, kẻo báo hai lần.
	 */
	private static void canhNgay(MinecraftServer s) {
		if (s.isDedicatedServer()) return;
		long nay = Ngay.homNay(s), cu = ngay;
		ngay = nay;
		if (cu != Long.MIN_VALUE && nay > cu) NGAY_MOI.forEach(f -> thu(() -> f.chay(s, nay)));
	}

	/**
	 * Chơi đơn: mixin của dqquai nằm ở mục "server" nên không gắn; SinhDonMixin và SinhRiengDonMixin gọi hàm này ngay trước khi quái sinh tự nhiên vào thế giới.
	 * Chỉ chạy móc trước khi quay hạng (SinhQuai thay da, tự hỏi nd.quai), không quay hạng 1.5. Server riêng đã đi qua XepHang.sinhTuNhien nên thôi,
	 * kẻo thay da hai lần.
	 */
	public static Entity sinhDon(Entity e) {
		if (e.level() instanceof ServerLevel w && !w.getServer().isDedicatedServer()) e.getSelfAndPassengers().forEach(x -> {
			if (x instanceof Mob m) XepHang.truocHang.accept(m);
		});
		return e;
	}

	/** Người đứng sau đòn này: người đánh, người bắn, hoặc chủ của con thú. */
	private static net.minecraft.world.entity.Entity nguoi(DamageSource s) {
		var ke = s.getEntity();
		return ke instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwner() != null ? o.getOwner() : ke;
	}

	private static void thu(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] loi trong mot moc", e);
		}
	}
}
