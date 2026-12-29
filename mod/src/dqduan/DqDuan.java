package dqduan;

import dqchung.LenhChoi;
import dqchung.ManHinh;
import dqchung.SoDo;
import dqchung.SuKien;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/** Phím G và Bảng Dự Án Chung. Chỉ chạy ở server, mọi luật kiểm ở server. */
public final class DqDuan implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqduan");
	static @Nullable MinecraftServer may;

	@Override
	public void onInitializeServer() {
		SuKien.ngheRaidThang(ChienTich::raid);
		SuKien.ngheBossHa(ChienTich::boss);
		SuKien.ngheRaidDoiTrangThai((cu, moi) -> Bay.khiRaid(moi));
		SuKien.ngheRaidDoiTrangThai(Viec::khiRaid);

		LenhChoi.dang("viec", (p, a) -> ManHinh.mo(p, "viec"));
		LenhChoi.dang("dq bang", (p, a) -> ManHinh.mo(p, "bang"));
		LenhChoi.dang("dq khanhthanh", Xay::lenh);
		LenhChoi.dang("dq ten", Xay::ten);
		LenhChoi.dang("dq ghe", Xay::ghe);
		LenhChoi.dang("dq tenkyquan", Xay::tenKyQuan);
		Bang.dangKy();
		Viec.dangKy();
		TuKiem.khoiDong();

		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			may = s;
			Tim.napBang();
			moSo(s);
			Bay.mo();
			Viec.mo();
			GiaoThua.mo();
			Bang.quen();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			// trước lúc lưu người chơi: quyền bay do mod cấp không được nằm trong dữ liệu người chơi
			Bay.thuHet(s);
			SoLieu.xaHet();
			So.chotHet();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			So.dong();
			Xay.quen();
			may = null;
		});
		// đồ góp chỉ được ghi xuống đĩa cùng lúc game ghi túi người chơi: sập giữa chừng thì cả hai cùng lùi, không mất, không nhân đôi
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> So.chotHet());

		ServerTickEvents.END_SERVER_TICK.register(s -> {
			chay("so", () -> So.tick(s));
			chay("tim", () -> Tim.tick(s));
			chay("bay", () -> Bay.tick(s));
			chay("bang", () -> Bang.tick(s));
			chay("viec", () -> Viec.tick(s));
			chay("giaothua", () -> GiaoThua.tick(s));
		});
		ServerPlayerEvents.JOIN.register(p -> {
			Bay.vao(p);
			Viec.vao(p);
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			Bay.roi(p);
			Viec.roi(p);
			Xay.roi(p.getUUID());
			SoLieu.xa(p.getUUID());
			So.chot(p.getUUID());
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (e instanceof ServerPlayer p && nguon.getEntity() != null && nguon.getEntity() != p) Bay.trungDon(p);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e instanceof ServerPlayer p) SoDo.ghi("chet", p.getUUID(), null);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> Bang.khiNap(e, w));
		UseBlockCallback.EVENT.register(Bang::chamKhoi);
		PlayerBlockBreakEvents.AFTER.register((w, p, pos, khoi, be) -> SoLieu.dao(p, khoi)); // veinminer cũng đi qua đây
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			Lenh.dangKy(d);
			TuKiem.lenh(d);
		});
	}

	/** Mixin gọi ngay sau khi game ghi túi của một người (kể cả khi hệ khác lưu mọi túi): đồ họ góp đã rời túi trên đĩa thì sổ cũng phải ghi có. */
	public static void daGhiTui(UUID u) {
		So.chot(u);
	}

	/** Đọc sổ lúc mở thế giới rồi dựng lại các tệp suy ra từ sổ. */
	static void moSo(MinecraftServer s) {
		So.mo(s);
		Lenh.ghiLaiVungNha();
	}

	/** Một phần hỏng không được kéo sập server hay chặn các phần khác. */
	private static void chay(String ten, Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			LOG.error("[DuAn] loi o phan {}", ten, e);
		}
	}

	// ---------- Chữ ----------
	/** Dòng chat của mod: mang dấu qt:hien, không thì bộ lọc chat bỏ. */
	static MutableComponent hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion("qt:hien"));
	}

	static void bao(ServerPlayer p, String t, ChatFormatting mau) {
		p.sendSystemMessage(hien(t, mau));
	}

	/** Chữ bấm được, chạy lệnh người chơi. */
	static MutableComponent nut(String chu, String lenh) {
		return Component.literal(" [" + chu + "]").withStyle(x -> x.withColor(ChatFormatting.AQUA).withInsertion("qt:hien").withClickEvent(new ClickEvent.RunCommand(lenh)));
	}

	static void noi(Component c) {
		if (may == null) return;
		for (ServerPlayer p : may.getPlayerList().getPlayers()) p.sendSystemMessage(c);
		LOG.info("[DuAn] {}", c.getString());
	}

	static void noi(String t, ChatFormatting mau) {
		noi(hien(t, mau));
	}
}
