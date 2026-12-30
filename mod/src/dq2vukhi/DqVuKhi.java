package dq2vukhi;

import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Lenh2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/** Cửa vào của vũ khí và công cụ 2.0: dựng món, bậc đang cầm, lệnh quản trị /dq20 mon, luật giữ món. */
final class DqVuKhi implements Goi2 {
	private static final int NHO = 10;
	private static final int KE_TOI_DA = 40;

	private record Bac(int luc, int bac) {}

	private static final Map<UUID, Bac> BAC = new HashMap<>();

	@Override
	public void dangKy() {
		Noi.mon = DungMon2::tao;
		Noi.bac = DqVuKhi::bac;
		Lenh2.dang("mon", DqVuKhi::lenh);
		Nhip2.RA.add(p -> BAC.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> BAC.clear());
		ChanMon.dangKy();
	}

	/** Công tắc của loại món này đang bật; mã lạ là false. */
	static boolean bat(String ma) {
		return Kho2.mot("vukhi", ma) != null ? Bat.co("nd.vukhi") : Kho2.mot("congcu", ma) != null && Bat.co("nd.congcu");
	}

	/** Bậc của món 2.0 ở tay chính, nhớ 10 tick vì được hỏi trong từng đòn. Công tắc tắt thì món là đồ thường, bậc 0. */
	private static int bac(ServerPlayer p) {
		int nay = Nhip2.tick();
		Bac b = BAC.get(p.getUUID());
		if (b == null || !conNho(b.luc, nay)) {
			var mon = p.getMainHandItem();
			String ma = Mon2.ma(mon);
			BAC.put(p.getUUID(), b = new Bac(nay, !ma.isEmpty() && bat(ma) ? Math.clamp(Mon2.bac(mon), 0, 12) : 0));
		}
		return b.bac;
	}

	/** Nhịp lùi (server vừa mở lại) thì coi như đã cũ. */
	static boolean conNho(int luc, int nay) {
		return nay >= luc && nay - luc < NHO;
	}

	// ---------- /dq20 mon <mã> [bậc] ----------
	private static void lenh(CommandSourceStack n, String[] a) {
		String ma = a.length == 0 ? "" : a[0];
		int bac = docBac(a);
		if (Mon2.duLieu(ma) == null) {
			List<String> ds = timMa(ma);
			Lenh2.tra(n, "Dùng: /dq20 mon <mã> [bậc]. " + (ds.isEmpty() ? "Không có mã nào chứa \"" + ma + "\"." : "Mã có sẵn: " + String.join(", ", ds.subList(0, Math.min(KE_TOI_DA, ds.size()))) + (ds.size() > KE_TOI_DA ? " và " + (ds.size() - KE_TOI_DA) + " mã nữa." : ".")));
			return;
		}
		if (bac < 0) {
			Lenh2.tra(n, "Bậc phải là số từ 1 tới 12, bỏ trống thì lấy bậc trong tệp.");
			return;
		}
		ServerPlayer p = n.getPlayer();
		if (p == null) {
			Lenh2.tra(n, "Lệnh này phải do người chơi gõ, vì món vào túi người gõ.");
			return;
		}
		if (Noi.mon.tao(ma, bac, p.registryAccess()).isEmpty()) {
			Lenh2.tra(n, "Tệp của " + ma + " bị hỏng, xem log server.");
			return;
		}
		Qua2.trao(n.getServer(), p.getUUID(), ma, bac, 1, "quản trị");
		if (!bat(ma)) Lenh2.tra(n, "Công tắc của loại món này đang tắt nên các chiêu trên món chưa chạy.");
	}

	/** Bậc ở tham số thứ hai: 0 khi bỏ trống, -1 khi gõ sai. */
	static int docBac(String[] a) {
		if (a.length < 2) return 0;
		return a[1].matches("[1-9]|1[0-2]") ? Integer.parseInt(a[1]) : -1;
	}

	private static List<String> timMa(String phan) {
		List<String> ra = new ArrayList<>();
		for (String loai : List.of("vukhi", "congcu")) for (String m : Kho2.tatCa(loai).keySet()) if (m.contains(phan)) ra.add(m);
		return ra;
	}
}
