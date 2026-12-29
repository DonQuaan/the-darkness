package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Tự kiểm nút nạp thêm công trình. Chỉ có trên server thử: lệnh console quantri-tukiem-napthem (khoảng 5 phút, chạy theo nhịp, kết quả ở log, dòng [TuKiem]);
 * quantri-tukiem-napthem dem in số công trình đang có trong sổ, để so trước và sau khi khởi động lại.
 */
final class TuKiemNapThem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String OW = "minecraft:overworld";
	private static int dat, hong;
	private static BanDo bd;
	/** Mỗi bước trả true khi xong, false thì nhịp sau hỏi lại. */
	private static final ArrayDeque<Buoc> buoc = new ArrayDeque<>();
	private static long gio = 1_000_000_000_000L;
	private static final List<Long> nhip = new ArrayList<>();
	private static int han;
	/** Trạng thái công tắc trước khi thử, trả lại khi xong. */
	private static boolean cuBat, cuMo;
	private static Runnable traAnh = () -> {};

	private interface Buoc {
		boolean lam(MinecraftServer s) throws Exception;
	}

	private TuKiemNapThem() {}

	static void mo(BanDo b, java.util.Map<String, Bridge.Handler> cacDuong) {
		if (!BAT) return;
		bd = b;
		duong = cacDuong;
	}

	static void dangKy() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("quantri-tukiem-napthem")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(c -> {
				if (c.getSource().getEntity() != null || bd == null || !buoc.isEmpty()) return 0;
				dat = hong = 0;
				cuBat = CongTac.bat("napthem");
				cuMo = CongTac.bat("bandomo");
				xepBuoc(c.getSource().getServer());
				return 1;
			})
			.then(Commands.literal("dem").executes(c -> {
				if (c.getSource().getEntity() != null || bd == null) return 0;
				Bridge.LOG.info("[TuKiem] napthem dem: {}", bd.nap.so(new JsonObject(), true, true).get("chieu"));
				return 1;
			}))));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (buoc.isEmpty()) return;
			long[] t = s.getTickTimesNanos();
			nhip.add(t[s.getTickCount() % t.length]);
			try {
				if (++han > 12_000) throw new IllegalStateException("qua 10 phut");
				if (!buoc.peek().lam(s)) return;
			} catch (Throwable e) {
				kiem("buoc nem loi", false, e);
				Bridge.LOG.error("[TuKiem] napthem", e);
				buoc.clear();
				buoc.add(x -> true);
			}
			han = 0;
			buoc.poll();
			if (buoc.isEmpty()) {
				bd.nap.gio = System::currentTimeMillis;
				bd.nap.thuLoi = false;
				traAnh.run();
				traAnh = () -> {};
				CongTac.dat("bandomo", cuMo);
				CongTac.dat("napthem", cuBat);
				Bridge.LOG.info("[TuKiem] XONG napthem: {} dat, {} HONG", dat, hong);
			}
		});
	}

	private static void kiem(String ten, boolean dung, Object them) {
		if (dung) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} napthem: {} {}", dung ? "DAT" : "HONG", ten, them);
	}

	private static JsonObject hoi(Object... kv) {
		JsonObject o = new JsonObject();
		for (int i = 0; i < kv.length; i += 2) {
			if (kv[i + 1] instanceof Number n) o.addProperty((String) kv[i], n);
			else o.addProperty((String) kv[i], (String) kv[i + 1]);
		}
		return o;
	}

	private static boolean ok(JsonObject o) {
		return o.get("ok").getAsBoolean();
	}

	private static int soCt(String chieu) {
		for (var e : bd.nap.so(hoi("chieu", chieu), true, true).getAsJsonArray("chieu")) {
			var m = e.getAsJsonObject();
			if (m.get("chieu").getAsString().equals(chieu)) return m.get("ct").getAsInt();
		}
		return -1;
	}

	/** Trung vị, p95, lớn nhất (ms) của các nhịp từ lần gọi trước. */
	private static String nhipGan() {
		long[] a = nhip.stream().mapToLong(x -> x).sorted().toArray();
		nhip.clear();
		return a.length == 0 ? "khong co nhip" : String.format(java.util.Locale.ROOT, "%d nhip, trung vi %.1f ms, p95 %.1f ms, lon nhat %.1f ms", a.length, a[a.length / 2] / 1e6, a[a.length * 95 / 100] / 1e6, a[a.length - 1] / 1e6);
	}

	/** Số tệp vùng và tổng byte đất trên đĩa: quét không được làm tăng. */
	private static String dia(MinecraftServer s) throws Exception {
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("dimensions/minecraft/overworld/region");
		long[] n = new long[2];
		if (Files.isDirectory(goc)) try (var ds = Files.list(goc)) {
			for (Path p : ds.toList()) {
				n[0]++;
				n[1] += Files.size(p);
			}
		}
		return n[0] + " tep " + n[1] + " byte";
	}

	private static int nap;

	private static int daNap(MinecraftServer s) {
		int t = 0;
		for (var w : s.getAllLevels()) t += w.getChunkSource().getLoadedChunksCount();
		return t;
	}

	private static void xepBuoc(MinecraftServer s0) {
		int[] truoc = new int[1];
		int[] demTuNgam = new int[1];
		String[] diaTruoc = new String[1];
		buoc.add(s -> {
			thuan(s);
			return true;
		});
		// công tắc napthem tắt
		buoc.add(s -> {
			CongTac.dat("napthem", false);
			kiem("cong tac napthem tat tu luc bat server thi chua doc so", cuBat || bd.nap.soCua(OW).hienTai() == null, "cu=" + cuBat);
			kiemTat("napthem tat, sau khi bat server");
			return true;
		});
		buoc.add(s -> {
			JsonObject o = bd.xem(hoi("chieu", OW, "x", 0, "z", 0, "r", 1000));
			if (!o.get("xong").getAsBoolean()) return false;
			kiem("napthem tat: luot quet cu van chay va du truong cu", o.getAsJsonArray("ds").size() > 50 && o.has("tienDo") && o.has("cat") && o.has("tong") && bd.nap.soLo() == 0, o.getAsJsonArray("ds").size() + " cong trinh");
			CongTac.dat("napthem", true);
			return true;
		});
		// chờ sổ đọc xong rồi dừng việc tự quét để đo riêng từng lô
		buoc.add(s -> bd.nap.soCua("minecraft:the_end").hienTai() != null);
		buoc.add(s -> {
			// đi đúng đường của trang: cờ congKhai trong yêu cầu, công tắc bandomo thật
			CongTac.dat("bandomo", false);
			JsonObject ck = hoi("congKhai", "true", "chieu", OW);
			kiem("cong tat (bandomo tat): so, ct, ds, nap khong lo gi va khong khoi viec", bd.so(ck).size() == 1 && bd.ct(ck).size() == 1
				&& bd.ds(ck).getAsJsonArray("ct").isEmpty() && !ok(bd.nap(ck)) && bd.nap.soLo() == 0, bd.nap.soLo());
			hoiQuaCong();
			return true;
		});
		buoc.add(s -> tra.stream().allMatch(java.util.concurrent.CompletableFuture::isDone));
		buoc.add(s -> {
			kiem("qua duong cua Bridge, bandomo tat: ct, ds dong, health bao dong", !mo(0) && tra.get(0).join().size() == 1 && !mo(1) && tra.get(1).join().getAsJsonArray("ct").isEmpty() && !tra.get(2).join().get("bandoDs").getAsBoolean(), tra.get(2).join());
			CongTac.dat("bandomo", true);
			hoiQuaCong();
			return true;
		});
		buoc.add(s -> tra.stream().allMatch(java.util.concurrent.CompletableFuture::isDone));
		buoc.add(s -> {
			kiem("qua duong cua Bridge, bandomo bat: ct, ds mo, health bao mo", mo(0) && mo(1) && tra.get(2).join().get("bandoDs").getAsBoolean() && bd.nap.soLo() == 0, tra.get(0).join());
			JsonObject o = bd.nap.nap(hoi("viec", "dung"), false, true);
			kiem("dung xong thi mo trang cung khong tu quet lai", ok(o) && bd.nap.so(hoi(), true, true).getAsJsonArray("lo").isEmpty(), o);
			bd.nap.gio = () -> gio;
			diaTruoc[0] = dia(s);
			nap = daNap(s);
			nhip.clear();
			return true;
		});
		cho(200);
		buoc.add(s -> {
			Bridge.LOG.info("[TuKiem] napthem nen, chua quet: {}", nhipGan());
			return true;
		});
		for (int lan = 1; lan <= 3; lan++) {
			int l = lan;
			buoc.add(s -> {
				truoc[0] = soCt(OW);
				gio += NapThem.CACH_MS + 1000;
				JsonObject o = bd.nap.nap(hoi("chieu", OW, "x", 0, "z", 0), true, true);
				kiem("lan bam " + l + ": xep dung mot lo co tran", ok(o) && o.get("vung").getAsInt() <= NapThem.LO_CHUNG && bd.nap.soLo() == 1, o.get("vung"));
				// lạm dụng: bấm dồn trong lúc lô đang chạy
				int gop = 0;
				for (int i = 0; i < 300; i++) if (bd.nap.nap(hoi("chieu", i % 2 == 0 ? OW : "minecraft:the_nether", "x", i * 500, "z", 0), true, true).has("gop")) gop++;
				kiem("lan bam " + l + ": 300 lan bam don deu gop vao lo dang chay", gop == 300 && bd.nap.soLo() == 1, gop);
				nhip.clear();
				return true;
			});
			buoc.add(s -> bd.nap.soLo() == 0);
			buoc.add(s -> {
				int sau = soCt(OW);
				kiem("lan bam " + l + ": so cong trinh tang", sau > truoc[0], truoc[0] + " -> " + sau);
				Bridge.LOG.info("[TuKiem] napthem lo {}: {} | {}", l, bd.nap.so(hoi(), true, true).get("cuoi"), nhipGan());
				int nhan = 0;
				for (int i = 0; i < 300; i++) if (ok(bd.nap.nap(hoi(), true, true))) nhan++;
				kiem("lan bam " + l + ": bam ngay sau khi xong thi bi gian cach", nhan == 0 && bd.nap.soLo() == 0, bd.nap.so(hoi(), true, true).get("choGiay"));
				return true;
			});
		}
		buoc.add(s -> {
			// thế giới tự lưu có thể ghi lại tệp cũ, nên chỉ so số tệp và số chunk đang nạp
			String sau = dia(s);
			kiem("quet khong tao tep vung moi, khong nap chunk", sau.split(" ")[0].equals(diaTruoc[0].split(" ")[0]) && daNap(s) <= nap + 4, diaTruoc[0] + " -> " + sau + ", chunk nap " + nap + " -> " + daNap(s));
			return true;
		});
		// đối chiếu với lượt quét cũ của trang quản trị quanh gốc toạ độ
		buoc.add(s -> {
			JsonObject o = bd.xem(hoi("chieu", OW, "x", 0, "z", 0, "r", 1000));
			if (!o.get("xong").getAsBoolean()) return false;
			Set<String> cu = new HashSet<>(), moi = new HashSet<>();
			for (var e : o.getAsJsonArray("ds")) {
				var m = e.getAsJsonObject();
				if (!m.get("daSinh").getAsBoolean() && Math.abs(m.get("x").getAsInt()) < 980 && Math.abs(m.get("z").getAsInt()) < 980) cu.add(m.get("id").getAsString() + " " + m.get("x") + " " + m.get("z"));
			}
			for (int a = -1; a <= 0; a++) for (int b = -1; b <= 0; b++) bd.nap.soCua(OW).duyet(SoCongTrinh.khoa(a, b), (id, x, z, that) -> moi.add(id + " " + x + " " + z));
			Set<String> sot = new HashSet<>(cu);
			sot.removeAll(moi);
			kiem("so khop luot quet cu quanh goc (" + cu.size() + " cong trinh doan theo hat giong)", !cu.isEmpty() && sot.isEmpty(), sot);
			return true;
		});
		buoc.add(s -> {
			JsonObject o0 = bd.nap.ct(hoi("chieu", OW, "muc", 0, "tx", 0, "tz", 0), true, true), o1 = bd.nap.ct(hoi("chieu", OW, "muc", 1, "tx", 0, "tz", 0), true, true);
			kiem("o ban do: muc 0 du, muc 1 chi cap 4 tro len hoac co boss", !o0.getAsJsonArray("ds").isEmpty() && o1.getAsJsonArray("loai").asList().stream()
				.allMatch(e -> e.getAsJsonObject().get("cap").getAsInt() >= 4 || e.getAsJsonObject().get("boss").getAsBoolean()), o0.getAsJsonArray("ds").size() + " va " + o1.getAsJsonArray("ds").size() + " muc, " + o0.toString().length() + " va " + o1.toString().length() + " byte");
			JsonObject d = bd.nap.ds(true, true);
			kiem("danh sach cho trang huong dan: loai cong trinh va boss", !d.getAsJsonArray("ct").isEmpty() && d.getAsJsonArray("boss").size() >= TimBoss.soBoss(), d.getAsJsonArray("ct").size() + " loai, " + d.getAsJsonArray("boss").size() + " boss, " + d.toString().length() + " byte");
			String het = o0 + "" + d + bd.nap.so(hoi(), true, true);
			kiem("tra loi cong khai khong co nguoi choi, can cu, hat giong", !het.contains("nguoi\"") && !het.contains("canCu") && !het.contains("seed") && !het.contains(Long.toString(s.overworld().getSeed())), "");
			// "gần tâm nhất" và "đủ trong X khối quanh tâm" tính từ tâm thật, không phải giữa vùng
			int[] g = bd.nap.tam(OW);
			java.util.Map<String, Long> gan = new java.util.HashMap<>();
			for (long k : bd.nap.soCua(OW).cacVung()) bd.nap.soCua(OW).duyet(k, (id, x, z, that) -> gan.merge(id, (long) (x - g[0]) * (x - g[0]) + (long) (z - g[1]) * (z - g[1]), Math::min));
			boolean dungGan = !gan.isEmpty();
			for (var e : d.getAsJsonArray("ct")) {
				var a = e.getAsJsonArray();
				if (!a.get(4).getAsString().equals(OW)) continue;
				long x = a.get(6).getAsInt() - g[0], z = a.get(7).getAsInt() - g[1];
				dungGan &= gan.get(a.get(0).getAsString()) == x * x + z * z;
			}
			int xa = 0;
			for (var e : bd.nap.so(hoi(), true, true).getAsJsonArray("chieu")) if (e.getAsJsonObject().get("chieu").getAsString().equals(OW)) xa = e.getAsJsonObject().get("xa").getAsInt();
			// mép gần nhất cách tâm ít nhất số vòng ngoài x 2048, và không thể vượt quá khi tâm nằm giữa vùng
			int vong = bd.nap.soCua(OW).vongDu(SoCongTrinh.vungCua(g[0]), SoCongTrinh.vungCua(g[1])), canh = SoCongTrinh.CANH;
			boolean trongVong = vong > 0 && xa >= (vong - 1) * canh && xa <= vong * canh - canh / 2;
			for (int a : new int[] {-1, 1}) for (int b : new int[] {-1, 1}) trongVong &= !bd.nap.soCua(OW).can(SoCongTrinh.khoa(SoCongTrinh.vungCua(g[0] + a * (xa - 1)), SoCongTrinh.vungCua(g[1] + b * (xa - 1))));
			kiem("gan tam nhat va ban kinh da du tinh tu tam that", dungGan && trongVong, "gan " + dungGan + ", tam " + g[0] + " " + g[1] + ", " + vong + " vong, du " + xa + " khoi");
			demTuNgam[0] = soCt(OW);
			Path f = bd.nap.soCua(OW).file;
			bd.nap.soCua(OW).luu();
			var lai = new SoCongTrinh(f, s.overworld().getSeed(), BanDo::coBoss);
			lai.doc();
			int[] n = new int[2];
			bd.nap.soCua(OW).cacVung().forEach(k -> n[0] += bd.nap.soCua(OW).dong(k).size());
			lai.cacVung().forEach(k -> n[1] += lai.vung(k).d().length / SoCongTrinh.O);
			kiem("ghi ra dia roi doc lai du vung va cong trinh", lai.soVung() == bd.nap.soCua(OW).soVung() && n[0] == demTuNgam[0] && n[1] >= n[0], lai.soVung() + " vung, " + n[1] + " cong trinh, tep " + Files.size(f) + " byte");
			return true;
		});
		// đoán theo hạt giống so với đất thật: sinh sáu chunk gốc công trình gần tâm, coi như đã có người tới và đã công bố, rồi cho soát lại
		List<int[]> mau = new ArrayList<>();
		buoc.add(s -> {
			var so = bd.nap.soCua(OW);
			Set<Integer> loai = new HashSet<>();
			for (long k : so.cacVung().stream().sorted(java.util.Comparator.comparingLong(k -> Math.abs((long) net.minecraft.world.level.ChunkPos.getX(k)) + Math.abs((long) net.minecraft.world.level.ChunkPos.getZ(k)))).toList()) for (int[] d : so.dong(k)) if ((d[0] & 1) == 0 && mau.size() < 6 && loai.add(d[0])) mau.add(d);
			for (int[] d : mau) s.overworld().setChunkForced(d[2] >> 4, d[3] >> 4, true);
			return true;
		});
		buoc.add(s -> {
			for (int[] d : mau) if (s.overworld().getChunkSource().getChunkNow(d[2] >> 4, d[3] >> 4) == null) return false;
			s.saveEverything(true, true, true);
			for (int[] d : mau) {
				s.overworld().setChunkForced(d[2] >> 4, d[3] >> 4, false);
				bd.daToi.danh(OW, d[2] >> 4, d[3] >> 4);
			}
			traAnh = bd.daToi.giuAnh();
			long luc = System.currentTimeMillis();
			kiem("anh da toi cong bo sau hai luot", bd.daToi.xoay(luc + 3_600_000) && bd.daToi.xoay(luc + 7_200_000) && mau.stream().allMatch(d -> bd.daToi.coCong(OW, d[2] >> 4, d[3] >> 4)), "");
			bd.nap.doiChieu();
			return true;
		});
		cho(40);
		buoc.add(s -> {
			if (bd.nap.soLo() > 0) return false;
			int trung = 0;
			var so = bd.nap.soCua(OW);
			for (int[] d : mau) if (so.dong(SoCongTrinh.khoa(SoCongTrinh.vungCua(d[2]), SoCongTrinh.vungCua(d[3]))).stream().anyMatch(e -> e[0] == d[0] + 1 && e[1] == d[1] && e[2] == d[2] && e[3] == d[3])) trung++;
			kiem("doan theo hat giong trung dat that, chuyen sang dau da toi", mau.size() == 6 && trung == 6, trung + "/" + mau.size());
			return true;
		});
		// quản trị: nhiều chiều một lần, bấm lại thì nhập, dừng được
		buoc.add(s -> {
			JsonObject o = bd.nap.nap(hoi("viec", "chay", "r", 24000), false, false);
			int lo = bd.nap.soLo();
			bd.nap.nap(hoi("viec", "chay", "r", 24000), false, false);
			kiem("quan tri nap moi chieu, bam lai khong nhan doi lo", ok(o) && lo >= 3 && bd.nap.soLo() == lo, o.get("vung") + " vung, " + lo + " lo");
			return true;
		});
		cho(100);
		buoc.add(s -> {
			bd.nap.nap(hoi("viec", "dung"), false, false);
			kiem("nut dung: het lo", bd.nap.soLo() == 0, "");
			return true;
		});
		// mọi công trình đều tính lỗi: vùng không được coi là đã xét, hàng vẫn chạy hết; hết lỗi thì bấm lại là đủ
		String end = "minecraft:the_end";
		buoc.add(s -> {
			bd.nap.thuLoi = true;
			return ok(bd.nap.nap(hoi("viec", "chay", "chieu", end, "x", 60000, "z", 60000, "r", 2000), false, false));
		});
		buoc.add(s -> bd.nap.soLo() == 0);
		buoc.add(s -> {
			bd.nap.thuLoi = false;
			var so = bd.nap.soCua(end);
			int v = SoCongTrinh.vungCua(60000);
			kiem("cong trinh tinh loi: lo van xong, vung ghi la con thieu", so.soVung() >= 9 && so.can(SoCongTrinh.khoa(v, v)) && so.soThieu() >= 9 && soCt(end) == 0, so.soThieu() + " vung thieu");
			bd.nap.nap(hoi("viec", "dung"), false, false);
			return ok(bd.nap.nap(hoi("viec", "chay", "chieu", end, "x", 60000, "z", 60000, "r", 2000), false, false));
		});
		buoc.add(s -> bd.nap.soLo() == 0);
		buoc.add(s -> {
			var so = bd.nap.soCua(end);
			int v = SoCongTrinh.vungCua(60000);
			kiem("het loi, bam lai: vung du, co cong trinh", !so.can(SoCongTrinh.khoa(v, v)) && so.soThieu() == so.cacVung().stream().filter(so::can).count() && so.soCt() > 0, so.soCt() + " cong trinh, " + so.soThieu() + " vung thieu");
			return true;
		});
		// tắt công tắc giữa lúc đang quét: việc dừng, sổ trên đĩa đúng bằng sổ trong bộ nhớ và không đổi nữa; bật lại thì quét tiếp
		int[] vung = new int[2];
		String[] dau = new String[1];
		buoc.add(s -> {
			vung[0] = bd.nap.soCua(OW).soVung();
			return ok(bd.nap.nap(hoi("viec", "chay", "chieu", OW, "r", 24000), false, false));
		});
		buoc.add(s -> bd.nap.soCua(OW).soVung() >= vung[0] + 2);
		buoc.add(s -> {
			kiem("dang quet do thi tat napthem", bd.nap.soLo() > 0, bd.nap.soLo() + " lo");
			CongTac.dat("napthem", false);
			return true;
		});
		cho(60);
		buoc.add(s -> {
			kiemTat("napthem tat giua chung sau 3 giay");
			var so = bd.nap.soCua(OW);
			var lai = new SoCongTrinh(so.file, s.overworld().getSeed(), BanDo::coBoss);
			lai.doc();
			kiem("tat giua chung: tep so doc duoc, du moi vung da xong, khong con tep tam", !so.canLuu() && lai.soVung() == so.soVung() && so.soVung() >= vung[0] + 2 && !Files.exists(so.file.resolveSibling(so.file.getFileName() + ".tmp")), vung[0] + " -> " + lai.soVung() + " vung");
			vung[1] = so.soVung();
			dau[0] = Arrays.hashCode(Files.readAllBytes(so.file)) + " " + Files.getLastModifiedTime(so.file);
			bd.nap.doiChieu();
			return true;
		});
		cho(100);
		buoc.add(s -> {
			var so = bd.nap.soCua(OW);
			kiem("napthem tat: 5 giay sau so va tep khong doi", so.soVung() == vung[1] && dau[0].equals(Arrays.hashCode(Files.readAllBytes(so.file)) + " " + Files.getLastModifiedTime(so.file)) && bd.nap.soLo() == 0, dau[0]);
			CongTac.dat("napthem", true);
			JsonObject o = bd.nap.so(hoi("chieu", OW), false, false);
			kiem("bat lai: con nguyen so cu va quet tiep", o.get("mo").getAsBoolean() && so.soVung() == vung[1] && ok(bd.nap.nap(hoi("viec", "chay", "chieu", OW, "r", 24000), false, false)) && bd.nap.soLo() > 0, so.soVung() + " vung");
			return true;
		});
		buoc.add(s -> bd.nap.soCua(OW).soVung() > vung[1]);
		buoc.add(s -> {
			bd.nap.nap(hoi("viec", "dung"), false, false);
			return true;
		});
	}

	private static java.util.Map<String, Bridge.Handler> duong;

	/** Gọi đúng hàm xử lý mà cổng quản trị gọi khi Worker hỏi; ở luồng khác vì có hàm phải đợi luồng chính. */
	private static java.util.concurrent.CompletableFuture<JsonObject> quaCong(String ten, Object... kv) {
		JsonObject b = hoi(kv);
		return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
			try {
				return new com.google.gson.Gson().toJsonTree(duong.get(ten).handle(b)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException(ten, e);
			}
		});
	}

	private static final List<java.util.concurrent.CompletableFuture<JsonObject>> tra = new ArrayList<>();

	private static void hoiQuaCong() {
		tra.clear();
		tra.add(quaCong("/bando/ct", "congKhai", "true", "chieu", OW, "muc", 0, "tx", 0, "tz", 0));
		tra.add(quaCong("/bando/ds", "congKhai", "true"));
		tra.add(quaCong("/health"));
	}

	private static boolean mo(int i) {
		return tra.get(i).join().get("mo").getAsBoolean();
	}

	/** Công tắc napthem đang tắt: bốn đường, cả công khai lẫn quản trị, chỉ báo tắt và không khởi việc. */
	private static void kiemTat(String luc) {
		boolean dung = true;
		for (boolean ck : new boolean[] {true, false}) {
			JsonObject so = bd.nap.so(hoi("chieu", OW), ck, true), ct = bd.nap.ct(hoi("chieu", OW, "muc", 0, "tx", 0, "tz", 0), ck, true), ds = bd.nap.ds(ck, true);
			for (JsonObject o : List.of(so, ct, ds)) dung &= !o.get("mo").getAsBoolean() && o.get("tat").getAsBoolean();
			dung &= so.size() == 2 && ct.size() == 2 && ds.getAsJsonArray("ct").isEmpty();
			JsonObject n = bd.nap.nap(hoi("viec", "chay", "chieu", OW, "x", 0, "z", 0, "r", 6000), ck, true);
			dung &= !ok(n) && n.get("loi").getAsString().contains("đang tắt");
		}
		kiem(luc + ": so, ct, ds, nap deu bao dang tat, khong khoi viec", dung && bd.nap.soLo() == 0, bd.nap.soLo() + " lo");
	}

	private static void cho(int nhipCho) {
		int[] n = {nhipCho};
		buoc.add(s -> --n[0] < 0);
	}

	/** Sổ, không cần thế giới thật. */
	private static void thuan(MinecraftServer s) throws Exception {
		Path f = Files.createTempFile("napthem", ".json");
		Files.delete(f);
		try {
			var a = new SoCongTrinh(f, 7, x -> x.contains("thap"));
			kiem("chua biet bo nao thi khong co gi phai quet", !a.can(SoCongTrinh.khoa(0, 0)) && a.vongDu(0, 0) == 0, "");
			a.datHienTai(List.of("m:lang#1", "m:thap#1"));
			kiem("so trong: vung nao cung thieu", a.thieu(SoCongTrinh.khoa(5, -9)).length == 2 && a.chon(0, 0, 1, 0, 0, 100).size() == 9 && a.chon(0, 0, 3, 3, 3, 1).getFirst() == SoCongTrinh.khoa(3, 3), "");
			int[] bo = a.hienTai();
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) a.ghi(SoCongTrinh.khoa(x, z), bo, List.of(new int[] {a.soCt("m:lang_a") * 2, bo[0], x * 2048 + 8, z * 2048 + 8}, new int[] {a.soCt("m:thap_a") * 2 + 1, bo[1], x * 2048 + 40, z * 2048 + 8}), 3);
			kiem("quet du 3 x 3 vung: vong du la 2", a.vongDu(0, 0) == 2 && a.chon(0, 0, 1, 0, 0, 9).isEmpty() && a.chon(0, 0, 2, 0, 0, 99).size() == 16, a.vongDu(0, 0));
			a.luu();
			kiem("luu xong thi het viec luu", !a.canLuu() && Files.exists(f), "");

			var b = new SoCongTrinh(f, 7, x -> x.contains("thap"));
			b.doc();
			b.datHienTai(List.of("m:lang#1", "m:thap#1"));
			List<String> doc = new ArrayList<>();
			b.duyet(SoCongTrinh.khoa(-1, 1), (id, x, z, that) -> doc.add(id + " " + x + " " + z + " " + that));
			kiem("mo lai: con nguyen, ke ca vung am", b.soVung() == 9 && b.soCt() == 18 && b.soBoss() == 9 && !b.can(SoCongTrinh.khoa(-1, -1)) && doc.equals(List.of("m:lang_a -2040 2056 false", "m:thap_a -2008 2056 true")), doc);

			// bản mới: thêm bộ boss, đổi luật bộ tháp
			var c = new SoCongTrinh(f, 7, x -> x.contains("thap"));
			c.doc();
			c.datHienTai(List.of("m:boss#1", "m:lang#1", "m:thap#2"));
			doc.clear();
			c.duyet(SoCongTrinh.khoa(0, 0), (id, x, z, that) -> doc.add(id));
			kiem("ban moi co them bo va doi bo: vung cu thieu dung hai bo do, dau cu cua bo bi doi thi an", c.thieu(SoCongTrinh.khoa(0, 0)).length == 2 && c.vongDu(0, 0) == 0 && doc.equals(List.of("m:lang_a")) && c.dong(SoCongTrinh.khoa(0, 0)).size() == 1 && c.soCt() == 9 && c.soBoss() == 0, doc + " " + Arrays.toString(c.thieu(SoCongTrinh.khoa(0, 0))));

			var d = new SoCongTrinh(f, 8, x -> x.contains("thap"));
			d.doc();
			Files.writeString(f, "{\"seed\":\"7\",\"vung\":[[1,");
			var e = new SoCongTrinh(f, 7, x -> x.contains("thap"));
			e.doc();
			kiem("khac hat giong hoac tep hong thi so trong", d.soVung() == 0 && e.soVung() == 0, "");
		} finally {
			Files.deleteIfExists(f);
		}
		JsonArray boss = BanDo.dsBoss();
		int coNoi = 0;
		for (var x : boss) if (!x.getAsJsonArray().get(2).getAsString().isEmpty() || !x.getAsJsonArray().get(3).getAsJsonArray().isEmpty()) coNoi++;
		kiem("boss lay tu du lieu dang chay, co noi gap", boss.size() >= TimBoss.soBoss() && coNoi >= 30, coNoi + " trong " + boss.size() + " co noi gap");
		kiem("chieu san dau va phong dungeon khong len ban do", bd.tam(new JsonObject()).getAsJsonArray("chieuCo").asList().stream().noneMatch(x -> x.getAsString().equals("thapdem:san") || x.getAsString().startsWith("mcendgame:")), "");
		kiem("toa do vung", SoCongTrinh.vungCua(-1) == -1 && SoCongTrinh.vungCua(0) == 0 && SoCongTrinh.vungCua(2048) == 1 && s.getLevel(Level.OVERWORLD) != null, "");
	}
}
