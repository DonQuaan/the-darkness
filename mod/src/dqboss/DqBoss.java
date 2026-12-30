package dqboss;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import dqchung.ThoiQuen;
import dqchung.CongTac;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mười hai boss dựng trên quái vanilla: nghi thức gọi, trận đánh, phần thưởng. */
public final class DqBoss implements DedicatedServerModInitializer {
	public static final String THE = "dqboss";
	public static final String LINH = "dqboss.linh";
	/** Con mang thẻ này chết thì mod ngoài cũng không được thả thêm đồ. */
	public static final String KHONG_ROI = "dqboss.khongroi";
	static final String VAT = "dqboss.vat";
	/** Dấu để CleanChat của mod quantri không lọc tin này. */
	static final String DAU_HIEN = "qt:hien";
	static final Logger LOG = LoggerFactory.getLogger("dqboss");
	/** Tổng thời gian xử lý (ns), chỉ bộ tự kiểm đọc. */
	static long ton;
	/** Tick nặng nhất (ns), chỉ bộ tự kiểm đọc. */
	static long nang;
	/** Có cho gọi trận mới (nghi thức, boss tự tìm tới, tặng sổ tay) không. Server riêng luôn cho; chơi đơn thì hỏi công tắc của DlChoiDon. */
	private static BooleanSupplier choGoi = () -> true;
	private static boolean daDangKy;

	@Override
	public void onInitializeServer() {
		dangKy(false, choGoi);
	}

	/**
	 * Nối trận boss vào game, đúng một lần cho cả phiên chạy: sự kiện sống suốt đời chương trình, còn thế giới thì mở đóng nhiều lần.
	 * choiDon: server tích hợp trong máy người chơi (DlChoiDon gọi); ở đó không có bộ tự kiểm và không có mixin báo lúc túi được ghi. Trả false nếu đã nối rồi.
	 */
	static boolean dangKy(boolean choiDon, BooleanSupplier cho) {
		if (daDangKy) return false;
		daDangKy = true;
		choGoi = cho;
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			if (choiDon) DlChoiDon.donSach(); // phòng khi thế giới trước sập, chưa kịp dọn lúc đóng
			CauHinh.doc();
			SoTran.mo(s);
			NghiThuc.quen();
			TuNhien.quen();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> SoTran.dong());
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (choiDon) SoTran.chotHet(); // game vừa ghi túi mọi người xong ngay trước sự kiện này
			else SoTran.luu();
		});
		ServerTickEvents.END_SERVER_TICK.register(DqBoss::tick);
		ServerEntityEvents.ENTITY_LOAD.register(SoTran::khiNap);
		ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> SoTran.khiGo(e));

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			if (e instanceof ServerPlayer p && SucBen.chanDon(p, s)) return false; // trước dòng dưới: quái raid không cần có trận boss nào
			if (SoTran.dang.isEmpty()) return true;
			Tran t = SoTran.cua(e.getUUID());
			return t == null || t.choDanh(s, st);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			SucBen.danhTrung(e, s);
			if (SoTran.dang.isEmpty()) return;
			Tran t = SoTran.cua(e.getUUID());
			if (t != null) t.sauDon(s);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register(DqBoss::choChet);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> {
			SucBen.danhTrung(e, s);
			if (SoTran.dang.isEmpty()) return;
			if (e instanceof ServerPlayer p) {
				for (Tran t : SoTran.dang.values()) t.nguoiChet(p);
				return;
			}
			Tran t = SoTran.cua(e.getUUID());
			if (t != null) t.khiChet(s);
		});

		UseBlockCallback.EVENT.register((p, w, tay, hit) -> {
			if (!(p instanceof ServerPlayer ai)) return net.minecraft.world.InteractionResult.PASS;
			for (Tran t : SoTran.dang.values()) if (t.loai.chamKhoi != null && t.w == w && t.boss != null) {
				var ra = t.loai.chamKhoi.cham(t, ai, tay, hit);
				if (ra != net.minecraft.world.InteractionResult.PASS) return ra;
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((p, w, tay, hit) -> choGoi.getAsBoolean() ? NghiThuc.chamKhoi(p, w, tay, hit) : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(ThoMo::goDa);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(BangVuong::chamCau);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(ThachVe::goCuoc);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(DiemVuong::danhSo);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(Pharaoh::chamPhien);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register(Pharaoh::chamPhien);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register(ChanBam::bam);
		UseItemCallback.EVENT.register((p, w, tay) -> {
			var so = SachBoss.moSo(p, w, tay);
			return so != net.minecraft.world.InteractionResult.PASS ? so : NghiThuc.dungDo(p, w);
		});
		ChonSach.dangKy();
		if (!choiDon) ThuBoss.khoiDong();
		ServerPlayConnectionEvents.JOIN.register((h, gui, s) -> s.execute(() -> {
			PhanThuong.traNo(h.player);
			PhanThuong.traHoan(h.player);
			if (choGoi.getAsBoolean()) SachBoss.phatLanDau(h.player);
			ChonSach.nhac(h.player);
		}));
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			SachBoss.lenh(d);
			if (choiDon) DlChoiDon.gacLenh(d);
			else ThuBoss.lenh(d); // mỗi lần dựng cây lệnh nó gắn thêm một nhịp, mà chơi đơn dựng lại cây lệnh mỗi lần mở thế giới
		});
		return true;
	}

	/** Mixin gọi ngay sau khi game ghi túi của một người. */
	public static void daGhiTui(UUID u) {
		SoTran.chot(u);
	}

	/** Mixin gọi khi một người chết sắp hồi sinh: trả chỗ ở bệ của trận boss, null = điểm hồi sinh thật. */
	public static @Nullable TeleportTransition hoiSinh(ServerPlayer p, TeleportTransition.PostTeleportTransition sau) {
		return Tran.hoiSinh(p, sau);
	}

	private static void tick(MinecraftServer s) {
		long a = System.nanoTime();
		try (var d = dqchung.DemMs.do_("boss")) {
			if (!SoTran.dang.isEmpty()) for (Tran t : List.copyOf(SoTran.dang.values())) {
				try {
					t.tick();
				} catch (RuntimeException e) {
					LOG.error("[Boss] tran {} loi, dung tran", t.loai.ma, e); // một trận hỏng không được kéo sập server
					t.ketThuc();
				}
			}
			if (choGoi.getAsBoolean()) {
				NghiThuc.tick(s);
				TuNhien.tick(s);
			} else { // vừa tắt giữa lúc đếm ngược: thôi luôn, lễ vật chỉ bị lấy khi boss đã ra nên không ai mất gì
				NghiThuc.quen();
				TuNhien.quen();
			}
			SoTran.don();
			if (s.getTickCount() % 100 == 0 && !SoTran.no.isEmpty()) for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p.isAlive() && SoTran.no.containsKey(p.getUUID())) PhanThuong.traNo(p);
			if (s.getTickCount() % 200 == 0 && SoTran.hetHan()) SoTran.luu();
			if (s.getTickCount() % 20 == 0 && !SoTran.hoan.isEmpty()) for (ServerPlayer p : s.getPlayerList().getPlayers()) PhanThuong.traHoan(p);
		}
		long x = System.nanoTime() - a;
		ton += x;
		nang = Math.max(nang, x);
	}

	private static boolean choChet(LivingEntity e, DamageSource s, float st) {
		if (SoTran.dang.isEmpty()) return true;
		Tran t = SoTran.cua(e.getUUID());
		if (t != null) return t.choChet(s);
		if (!e.entityTags().contains(LINH) || !(e instanceof Mob m)) return true;
		SucBen.danhTrung(m, s);
		m.setHealth(1);
		for (Tran x : List.copyOf(SoTran.dang.values())) x.linhChet(m);
		bien(m);
		return false; // biến mất luôn nên không rơi đồ, không cho kinh nghiệm, không kích hoạt mod khác
	}

	/** Gọi boss ra và báo cho mọi người. */
	static @Nullable Tran goi(LoaiBoss l, ServerLevel w, Vec3 c) {
		Tran t = Tran.moi(l, w, c);
		if (t == null) return null;
		t.noiLuc(0);
		Ve.am(w, c, l.tiengGam, 4, 0.7);
		Ve.hat(w, ParticleTypes.EXPLOSION_EMITTER, c.add(0, 1, 0), 1, 0, 0);
		SoTran.luu();
		return t;
	}

	static void bien(Mob m) {
		if (m.level() instanceof ServerLevel w) Ve.hat(w, ParticleTypes.POOF, m.position().add(0, m.getBbHeight() / 2, 0), 20, 0.4, 0.05);
		SoTran.xoa(m);
	}

	/** Tin hệ thống chắc chắn hiện ra với người chơi. */
	static MutableComponent hien(String s, ChatFormatting mau) {
		return Component.literal(s).withStyle(x -> x.withColor(mau).withInsertion(DAU_HIEN));
	}

	/** Người trong trận uống xong thuốc hoặc ăn xong táo vàng: ghi nấc tim lúc bắt đầu dùng (công tắc thoiquen). */
	public static void uongXong(ServerPlayer p, ItemStack mon, float mau) {
		DiemVuong.uong(p, mon);
		if (!CongTac.bat("thoiquen")) return;
		var thuoc = mon.get(DataComponents.POTION_CONTENTS);
		boolean dung = mon.is(Items.GOLDEN_APPLE) || mon.is(Items.ENCHANTED_GOLDEN_APPLE) || mon.is(Items.POTION) && thuoc != null && thuoc.hasEffects();
		if (!dung || SoTran.dang.values().stream().noneMatch(t -> !t.xong && t.gan.contains(p))) return;
		// mỗi tim là 2 máu, mỗi nấc 2 tim
		ThoiQuen.ghi(p.getUUID(), "moc_thuoc", "t" + Math.min(20, (int) (mau / 4) * 2));
	}
}
