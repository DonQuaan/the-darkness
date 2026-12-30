package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dq2coche.CcKhoiPhucNhaSauTonHai.KhoiNha;
import dq2nen.BaiThu2;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.KhungCoChe;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 17 cơ chế giữ đồ trong sổ, mỗi cơ chế một mục: phát đồ gì, gửi vào bằng đường nào của người chơi, rút ra thế nào, đếm tổng ra sao. Mỗi mục dùng món
 * riêng nên lệch ở đâu là biết ngay cơ chế nào; chỉ ngọc lục bảo là chung của chợ ký gửi và đơn đặt hàng, đếm gộp ở cả hai.
 */
final class Thu2GiuDoMuc {
	/** Ô (x, z) của sàn có thùng hay khối mà cơ chế động tới. */
	static final int[][] CHO_CO_DO = {{-15, -5}, {-10, -5}, {-5, -15}, {11, -15}, {13, -15}, {3, -15}, {5, -15}};
	private static final int[][] TUONG = {{11, 1}, {12, 1}, {13, 1}, {11, 2}, {12, 2}, {13, 2}};
	private static final String TRAM = "thu_giu_do";

	/** Một thao tác; doi khác null thì đợi tới khi đúng rồi mới làm. */
	record Buoc(BooleanSupplier doi, BaiThu2.Viec viec) {}

	/** Các bước rút theo bài (bài 2 và bài 4 có cơ chế rút hai kiểu khác nhau). */
	interface Rut { List<Buoc> theo(int chang); }

	/** nen: phát đồ, trước mốc. tong: đếm từng thứ ở mọi chỗ. giu: số đang nằm trong sổ, 0 là sổ trống. khongRut: lý do cơ chế không có đường rút ra, rỗng là có. */
	record Muc(String ma, BaiThu2.Viec nen, List<Buoc> gui, Rut rut, Supplier<JsonObject> tong, LongSupplier giu, String khongRut) {}

	private final Thu2GiuDoLuot l;
	private final List<Muc> ra = new ArrayList<>();

	Thu2GiuDoMuc(Thu2GiuDoLuot l) { this.l = l; }

	List<Muc> tatCa() {
		beCa();
		cho();
		congTruong();
		cong();
		dayCheTao();
		donDatHang();
		hopThu();
		huyHoi();
		nha();
		truyNa();
		sanh();
		khoBau();
		tiepSuc();
		tramBien();
		tramSua();
		goong();
		xuong();
		return List.copyOf(ra);
	}

	private static Buoc lam(BaiThu2.Viec v) { return new Buoc(null, v); }

	private void muc(String ma, BaiThu2.Viec nen, List<Buoc> gui, List<Buoc> rut, Supplier<JsonObject> tong, LongSupplier giu) { ra.add(new Muc(ma, nen, gui, c -> rut, tong, giu, "")); }

	private static JsonObject dem(Object... x) {
		JsonObject o = new JsonObject();
		for (int i = 0; i < x.length; i += 2) o.addProperty((String) x[i], (Number) x[i + 1]);
		return o;
	}

	private static JsonObject so(String ma) { return SoTG.so("cc_" + ma); }

	private static JsonObject so(String ma, String muc) { return so(ma).has(muc) ? so(ma).getAsJsonObject(muc) : new JsonObject(); }

	private static List<JsonObject> cacDong(JsonObject o) { return o.entrySet().stream().map(e -> e.getValue().getAsJsonObject()).toList(); }

	private static String khoaDau(JsonObject o) { return o.keySet().stream().findFirst().orElseThrow(() -> new IllegalStateException("so khong co dong nao")); }

	private static void bam(ServerPlayer p, String ma, String nut) throws ReflectiveOperationException { Thu2GiuDoLuot.bam(p, ma, nut); }

	/** Số món loại m trong một món đã ghi thành chữ ở sổ. */
	private long trongSo(JsonElement x, Item m) {
		ItemStack s = ItemStack.CODEC.parse(l.w.registryAccess().createSerializationContext(JsonOps.INSTANCE), x).result().orElse(ItemStack.EMPTY);
		return s.is(m) ? s.getCount() : 0;
	}

	private static long trongThung(Container c, Item m) {
		long n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(m)) n += c.getItem(i).getCount();
		return n;
	}

	private Container thung(int x, int y, int z) {
		if (l.w.getBlockEntity(l.o(x, y, z)) instanceof Container c) return c;
		throw new IllegalStateException("khong thay thung o " + l.o(x, y, z).toShortString());
	}

	// ---------- 1. Bể cá ----------
	private void beCa() {
		String ma = "be_ca_trung_va_nhan_giong";
		LongSupplier giu = () -> cacDong(so(ma)).stream().mapToLong(x -> x.getAsJsonArray("ca").size()).sum();
		Buoc tha = lam(() -> {
			ServerPlayer p = l.a();
			l.dua(p, -18, -15);
			Thu2GiuDoLuot.cam(p, s -> s.is(Items.TROPICAL_FISH_BUCKET));
			l.nhin(p, Vec3.atCenterOf(l.o(-15, 1, -15)));
			p.setShiftKeyDown(true);
			p.gameMode.useItem(p, l.w, p.getMainHandItem(), InteractionHand.MAIN_HAND);
			p.setShiftKeyDown(false);
		});
		Buoc vot = lam(() -> {
			l.dua(l.a(), -18, -15);
			bam(l.a(), ma, "vot:0");
		});
		muc(ma, () -> {
			l.dat(-15, 1, -15, Blocks.GLASS.defaultBlockState());
			for (int[] x : new int[][] {{-13, -15}, {-14, -14}, {-14, -16}}) l.dat(x[0], 1, x[1], Blocks.STONE.defaultBlockState());
			l.dat(-14, 1, -15, Blocks.WATER.defaultBlockState());
			Thu2GiuDoLuot.them(l.a(), BeCaCanh.xoCa("1,2,3"));
			Thu2GiuDoLuot.them(l.a(), BeCaCanh.xoCa("4,5,6"));
		}, List.of(tha, tha), List.of(vot, vot), () -> dem("con ca", l.coMon(Items.TROPICAL_FISH_BUCKET) + giu.getAsLong(), "cai xo", l.coMon(Items.TROPICAL_FISH_BUCKET) + l.coMon(Items.WATER_BUCKET)), giu);
	}

	// ---------- 2 và 6. Chợ ký gửi, đơn đặt hàng ----------
	private static final String CHO = "cho_nguoi_choi_ky_gui", DON = "don_dat_hang_giua_ban";

	private static long tienCho() { return so(CHO, "du").entrySet().stream().mapToLong(e -> e.getValue().getAsLong()).sum(); }

	private static long tienDon() {
		return cacDong(so(DON, "don")).stream().mapToLong(d -> {
			int can = Json2.nguyen(d, "can", 1), da = Json2.nguyen(d, "da", 0);
			return CcDonDatHangGiuaBan.traPhan(Json2.nguyen(d, "thuong", 0), can, da, can - da);
		}).sum();
	}

	private long ngoc() { return l.coMon(Items.EMERALD) + tienCho() + tienDon(); }

	private void cho() {
		LongSupplier hang = () -> cacDong(so(CHO, "treo")).stream().mapToLong(t -> trongSo(t.get("mon"), Items.DIAMOND)).sum();
		muc(CHO, () -> {
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.DIAMOND, 7));
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.DIAMOND, 3));
			Thu2GiuDoLuot.them(l.b2(), new ItemStack(Items.EMERALD, 4));
		}, List.of(lam(() -> {
			for (int n : new int[] {7, 3}) {
				Thu2GiuDoLuot.cam(l.a(), s -> s.is(Items.DIAMOND) && s.getCount() == n);
				bam(l.a(), CHO, "treo");
			}
		}), lam(() -> bam(l.b2(), CHO, "mua:" + so(CHO, "treo").entrySet().stream().filter(e -> trongSo(e.getValue().getAsJsonObject().get("mon"), Items.DIAMOND) == 3).findFirst().orElseThrow().getKey()))),
			List.of(lam(() -> bam(l.a(), CHO, "go:" + khoaDau(so(CHO, "treo")))), lam(() -> bam(l.a(), CHO, "rut"))),
			() -> dem("kim cuong", l.coMon(Items.DIAMOND) + hang.getAsLong(), "ngoc", ngoc()), () -> hang.getAsLong() + tienCho());
	}

	private void donDatHang() {
		muc(DON, () -> {
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.PACKED_MUD));
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.EMERALD, 4));
			Thu2GiuDoLuot.them(l.b2(), new ItemStack(Items.PACKED_MUD, 8));
		}, List.of(lam(() -> {
			Thu2GiuDoLuot.cam(l.a(), s -> s.is(Items.PACKED_MUD));
			bam(l.a(), DON, "dat");
		}), lam(() -> bam(l.b2(), DON, "giao:" + khoaDau(so(DON, "don"))))), List.of(lam(() -> bam(l.a(), DON, "huy:" + khoaDau(so(DON, "don"))))),
			() -> dem("bun kho", l.coMon(Items.PACKED_MUD), "ngoc", ngoc()), Thu2GiuDoMuc::tienDon);
	}

	// ---------- 3. Công trường ----------
	private void congTruong() {
		String ma = "cong_truong_gop_khoi_theo", gach = "minecraft:stone_bricks";
		LongSupplier giu = () -> cacDong(so(ma, "ct")).stream().flatMap(n -> cacDong(KhoiNha.muc(n, "kho")).stream()).mapToLong(k -> KhoiNha.so(k, gach)).sum();
		muc(ma, () -> {
			for (int x = -16; x <= -13; x++) for (int y = 1; y <= 2; y++) l.dat(x, y, 15, Blocks.STONE_BRICKS.defaultBlockState());
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.STONE_BRICKS, 5));
			Thu2GiuDoLuot.them(l.b2(), new ItemStack(Items.STONE_BRICKS, 3));
		}, List.of(lam(() -> {
			l.dua(l.a(), -13, 13);
			bam(l.a(), ma, "chup");
		}), lam(() -> {
			l.dua(l.a(), 13, 13);
			bam(l.a(), ma, "dang");
			bam(l.a(), ma, "nap:" + l.a().getStringUUID());
		}), lam(() -> {
			l.dua(l.b2(), 13, 11);
			bam(l.b2(), ma, "nap:" + l.a().getStringUUID());
		})), List.of(lam(() -> bam(l.a(), ma, "go:" + l.a().getStringUUID()))), () -> dem("gach da", l.coMon(Items.STONE_BRICKS) + giu.getAsLong()), giu);
	}

	// ---------- 4. Cổng và cầu sập ----------
	private void cong() {
		String ma = "cong_va_cau_sap_dong_mo";
		// không giữ đồ của ai: thứ phải đúng là không ô nào của cầu còn sót khối tạm mà sổ đã quên
		Supplier<JsonObject> tong = () -> {
			long sot = 0;
			for (int x = 3; x <= 5; x++) if (!l.w.getBlockState(l.o(x, 1, -15)).isAir() && !KhoiTam.la(l.w, l.o(x, 1, -15))) sot++;
			return dem("o sot khoi tam", sot);
		};
		muc(ma, () -> { for (int x = 3; x <= 5; x++) l.dat(x, 1, -15, Blocks.AIR.defaultBlockState()); }, List.of(lam(() -> {
			ServerPlayer p = l.a();
			l.dua(p, 4, -12);
			for (int i = 0; i < 2; i++) {
				l.nhin(p, Vec3.atLowerCornerOf(l.o(3 + 2 * i, 1, -15)).add(0.5, -0.05, 0.5));
				bam(p, ma, "goc:" + i);
			}
			bam(p, ma, "lap");
		}), lam(() -> bam(l.a(), ma, "doi:" + khoaDau(so(ma, "cong")))), lam(() -> {}), lam(() -> {
			if (!KhoiTam.la(l.w, l.o(4, 1, -15))) throw new IllegalStateException("cau chua dong");
		})), List.of(lam(() -> {
			l.dua(l.a(), 4, -12);
			bam(l.a(), ma, "bo:" + khoaDau(so(ma, "cong")));
		})), tong, () -> so(ma, "cong").size());
	}

	// ---------- 5. Dây chế tạo ----------
	private void dayCheTao() {
		String ma = "day_che_tao_lien_hoan";
		muc(ma, () -> {
			l.dat(-5, 1, -15, Blocks.BARREL.defaultBlockState());
			l.dat(-5, 2, -15, Blocks.CRAFTER.defaultBlockState());
			l.dat(-5, 3, -15, Blocks.BARREL.defaultBlockState());
			for (int y = 1; y <= 3; y++) thung(-5, y, -15).clearContent();
			thung(-5, 3, -15).setItem(0, new ItemStack(Items.OAK_LOG, 16));
		}, List.of(lam(() -> {
			l.dua(l.a(), -5, -12);
			thung(-5, 2, -15).setItem(0, new ItemStack(Items.OAK_LOG)); // mẫu công thức, lấy ra ngay nên không tính vào tổng
			l.nhin(l.a(), Vec3.atCenterOf(l.o(-5, 2, -15)));
			bam(l.a(), ma, "nhan");
			thung(-5, 2, -15).clearContent();
		}), lam(() -> bam(l.a(), ma, "them:" + khoaDau(so(ma, "ban"))))), List.of(lam(() -> bam(l.a(), ma, "dung:" + khoaDau(so(ma, "ban")))), lam(() -> bam(l.a(), ma, "bo:" + khoaDau(so(ma, "ban"))))),
			() -> dem("van (1 go = 4 van)", 4 * trongThung(thung(-5, 3, -15), Items.OAK_LOG) + trongThung(thung(-5, 1, -15), Items.OAK_PLANKS)), () -> so(ma, "ban").size());
	}

	// ---------- 7. Hộp thư ----------
	private void hopThu() {
		String ma = "hop_thu_va_gui_do";
		LongSupplier giu = () -> so(ma, "thu").entrySet().stream().flatMap(e -> e.getValue().getAsJsonArray().asList().stream()).map(JsonElement::getAsJsonObject).filter(t -> t.has("mon"))
			.mapToLong(t -> trongSo(t.get("mon"), Items.ECHO_SHARD)).sum();
		muc(ma, () -> {
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.ECHO_SHARD, 5));
			l.b2().setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(l.w.dimension(), l.o(3, 1, 0), 0, 0), true), false);
		}, List.of(lam(() -> {
			Thu2GiuDoLuot.cc(ma).moTrang(l.b2()); // mở trang một lần để có tên trong sổ người đã gặp
			Thu2GiuDoLuot.cam(l.a(), s -> s.is(Items.ECHO_SHARD));
			bam(l.a(), ma, "gui:" + l.b2().getStringUUID());
		})), List.of(lam(() -> {
			l.dua(l.b2(), 3, 0);
			bam(l.b2(), ma, "nhan");
		})), () -> dem("manh vong", l.coMon(Items.ECHO_SHARD) + giu.getAsLong()), giu);
	}

	// ---------- 8. Huy hội ----------
	private void huyHoi() {
		String ma = "huy_hoi", vat = "sap_rang_dong";
		LongSupplier giu = () -> cacDong(so(ma, "hoi")).stream().mapToLong(g -> KhoiNha.so(g.getAsJsonObject("kho"), vat)).sum();
		muc(ma, () -> NguyenLieu.cong(l.a(), vat, 25), List.of(lam(() -> {
			bam(l.a(), ma, "lap");
			bam(l.a(), ma, "gui:" + vat);
		})), List.of(lam(() -> bam(l.a(), ma, "rut:" + vat)), lam(() -> {
			bam(l.a(), ma, "roi");
			bam(l.a(), ma, "roi"); // bấm hai lần mới rời thật; người cuối rời thì hội tan
		})), () -> dem(vat, NguyenLieu.co(l.a(), vat) + giu.getAsLong()), giu);
	}

	// ---------- 9. Khôi phục nhà ----------
	private void nha() {
		String ma = "khoi_phuc_nha_sau_ton_hai", da = "minecraft:polished_andesite";
		LongSupplier giu = () -> cacDong(so(ma, "nha")).stream().mapToLong(n -> KhoiNha.so(KhoiNha.muc(n, "kho"), da)).sum();
		Buoc dung = lam(() -> {
			l.dua(l.a(), 12, -12);
			bam(l.a(), ma, "dung");
		});
		Buoc go = lam(() -> bam(l.a(), ma, "go"));
		ra.add(new Muc(ma, () -> {
			for (int[] x : TUONG) l.dat(x[0], x[1], -15, Blocks.POLISHED_ANDESITE.defaultBlockState());
			l.dua(l.a(), 13, -13);
			bam(l.a(), ma, "chup");
			for (int[] x : TUONG) l.dat(x[0], x[1], -15, Blocks.AIR.defaultBlockState()); // nhà bị phá, khối mất hẳn
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.POLISHED_ANDESITE, 10));
		}, List.of(lam(() -> {
			l.dua(l.a(), 12, -12);
			bam(l.a(), ma, "nap");
		})), c -> List.of(c == 2 ? dung : go), () -> { // bài 2 dựng lại bằng kho (khối vào chunk), bài 4 thôi giữ nhà (vật liệu về túi)
			long dat = 0;
			for (int[] x : TUONG) if (l.w.getBlockState(l.o(x[0], x[1], -15)).is(Blocks.POLISHED_ANDESITE)) dat++;
			return dem("da andesit", l.coMon(Items.POLISHED_ANDESITE) + dat + giu.getAsLong());
		}, giu, ""));
	}

	// ---------- 10. Lệnh truy nã ----------
	/** Trí nhớ "kẻ vừa hạ tôi" của cơ chế đang chạy thật: khung không giữ đối tượng cơ chế nhưng các móc đã gắn có giữ, nên lần theo trường của từng móc. */
	private static Map<UUID, CcLenhTruyNaGiuaBanBe.Ke> keVuaHa() throws ReflectiveOperationException {
		Set<Object> da = Collections.newSetFromMap(new IdentityHashMap<>());
		List<Object> ds = new ArrayList<>((Collection<?>) Thu2GiuDoLuot.truong(Nhip2.class, "NGUOI").get(null));
		for (int i = 0; i < ds.size() && i < 20000; i++) {
			Object x = ds.get(i);
			if (x instanceof CcLenhTruyNaGiuaBanBe) return ke(x);
			for (Field f : x.getClass().getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
				f.setAccessible(true);
				Object y = f.get(x);
				if (y != null && y.getClass().getName().startsWith("dq2") && da.add(y)) ds.add(y);
			}
		}
		throw new IllegalStateException("khong thay co che lenh truy na trong cac moc");
	}

	@SuppressWarnings("unchecked")
	private static Map<UUID, CcLenhTruyNaGiuaBanBe.Ke> ke(Object coChe) throws ReflectiveOperationException {
		return (Map<UUID, CcLenhTruyNaGiuaBanBe.Ke>) Thu2GiuDoLuot.truong(CcLenhTruyNaGiuaBanBe.class, "vua").get(coChe);
	}

	private void truyNa() {
		String ma = "lenh_truy_na_giua_ban_be", vat = "tro_canh";
		LongSupplier giu = () -> cacDong(so(ma, "lenh")).stream().mapToLong(x -> Json2.nguyen(x, "so", 0)).sum();
		muc(ma, () -> {
			for (Mob m : l.w.getEntitiesOfClass(Mob.class, new AABB(l.o(6, 1, 5)).inflate(4))) m.discard();
			NguyenLieu.cong(l.b2(), vat, 40);
		}, List.of(lam(() -> {
			Mob m = EntityTypes.HUSK.create(l.w, EntitySpawnReason.COMMAND);
			m.snapTo(Vec3.atBottomCenterOf(l.o(6, 1, 5)));
			m.setNoAi(true);
			m.setPersistenceRequired();
			l.w.addFreshEntity(m);
			// người giả của Carpet chết là thoát hẳn nên không đi được đường "bị quái hạ"; từ nút treo trở đi là đường thật
			keVuaHa().put(l.b2().getUUID(), new CcLenhTruyNaGiuaBanBe.Ke(m.getUUID(), l.w, m.getName().getString(), false, m.getBlockX(), m.getBlockZ()));
			bam(l.b2(), ma, "treo:0");
		})), List.of(lam(() -> bam(l.b2(), ma, "rut:" + khoaDau(so(ma, "lenh"))))), () -> dem(vat + " cua B", NguyenLieu.co(l.b2(), vat) + giu.getAsLong()), giu);
	}

	// ---------- 11. Sảnh hội ----------
	private void sanh() {
		String ma = "sanh_hoi_nang_cap", vat = "trang_su";
		LongSupplier giu = () -> cacDong(so(ma)).stream().mapToLong(x -> LuatSanh.so(LuatSanh.con(x, "gop"), "bia." + vat)).sum();
		ra.add(new Muc(ma, () -> NguyenLieu.cong(l.a(), vat, 6), List.of(lam(() -> bam(l.a(), ma, "gop:bia:" + vat))), c -> List.of(), () -> dem(vat, NguyenLieu.co(l.a(), vat) + giu.getAsLong()), giu,
			"gop de mo phong, co che khong co duong rut lai; chi doi chieu so da gop cong so con tren nguoi"));
	}

	// ---------- 12. Sổ kho báu ----------
	private void khoBau() {
		String ma = "so_kho_bau_ca_nhan", mon = "gold_ingot";
		LongSupplier giu = () -> HoSo.docSo(l.a(), "cc." + ma + ".sl." + mon) + HoSo.docSo(l.c(), "cc." + ma + ".sl." + mon);
		muc(ma, () -> Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.GOLD_INGOT, 20)), List.of(lam(() -> bam(l.a(), ma, "gui:" + mon)), lam(() -> bam(l.a(), ma, "cho:" + l.c().getUUID())),
			lam(() -> bam(l.a(), ma, "c:" + mon + ":64"))), List.of(lam(() -> bam(l.c(), ma, "cho:" + l.a().getUUID())), lam(() -> bam(l.c(), ma, "c:" + mon + ":64")), lam(() -> {
				if (Thu2GiuDoLuot.coNut(l.a(), ma, "ve")) bam(l.a(), ma, "ve");
				bam(l.a(), ma, "rut:" + mon);
			})), () -> dem("thoi vang", l.coMon(Items.GOLD_INGOT) + giu.getAsLong()), giu);
	}

	// ---------- 13. Tiếp sức ----------
	private void tiepSuc() {
		String ma = "tiep_suc_nguoi_vang", vat = "tro_canh";
		Supplier<List<JsonObject>> goi = () -> so(ma).has("goi") ? so(ma).getAsJsonArray("goi").asList().stream().map(JsonElement::getAsJsonObject).toList() : List.of();
		LongSupplier giu = () -> goi.get().stream().mapToLong(g -> Json2.nguyen(g, "so", 0)).sum();
		muc(ma, () -> NguyenLieu.cong(l.a(), vat, 40), List.of(lam(() -> bam(l.a(), ma, "gui:vl"))), List.of(lam(() -> bam(l.a(), ma, "rut:" + Json2.nguyen(goi.get().getFirst(), "n", 0)))),
			() -> dem(vat + " cua A", NguyenLieu.co(l.a(), vat) + giu.getAsLong()), giu);
	}

	// ---------- 14. Trạm biên ----------
	private void tramBien() {
		String ma = "tram_bien";
		LongSupplier giu = () -> so(ma).entrySet().stream().filter(e -> e.getKey().startsWith("kho.")).flatMap(e -> e.getValue().getAsJsonArray().asList().stream()).mapToLong(x -> trongSo(x, Items.AMETHYST_SHARD)).sum();
		Buoc vao = lam(() -> {
			l.dua(l.a(), 0, 10);
			String ct = Kho2.tatCa("congtrinh").entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false) && Json2.chu(e.getValue(), "kieu", "").equals("san_boss")).map(Map.Entry::getKey).sorted().findFirst().orElseThrow();
			BlockPos g = l.san;
			for (Noi.OCongTrinh f : Noi.VAO_CONG_TRINH) f.chay(l.a(), ct, new BoundingBox(g.getX() - 6, g.getY() - 1, g.getZ() + 4, g.getX() + 6, g.getY() + 10, g.getZ() + 16), 0, TRAM);
		});
		muc(ma, () -> Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.AMETHYST_SHARD, 5)), List.of(vao, lam(() -> {
			// công trình coi như đã xong việc bên trong, thay cho hạ 12 con quái: xác quái rơi đồ làm lệch túi
			SoTG.so("ctviec").add(TRAM, new JsonObject());
			try {
				bam(l.a(), ma, "nhan");
			} finally {
				SoTG.so("ctviec").remove(TRAM);
			}
			Thu2GiuDoLuot.cam(l.a(), s -> s.is(Items.AMETHYST_SHARD));
			bam(l.a(), ma, "cat");
		})), List.of(vao, lam(() -> {
			bam(l.a(), ma, "lay:0");
			bam(l.a(), ma, "bo");
		})), () -> dem("manh thach anh tim", l.coMon(Items.AMETHYST_SHARD) + giu.getAsLong()), giu);
	}

	// ---------- 15. Trạm sửa đồ ----------
	private void moDaMai() throws ReflectiveOperationException {
		ServerPlayer p = l.a();
		BlockPos da = l.o(0, 1, -15);
		l.dua(p, 0, -13);
		p.setShiftKeyDown(true);
		p.gameMode.useItemOn(p, l.w, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(da), Direction.SOUTH, da, false));
		p.setShiftKeyDown(false);
	}

	private void tramSua() {
		String ma = "tram_sua_do";
		Supplier<List<JsonObject>> ds = () -> so(ma).entrySet().stream().flatMap(e -> e.getValue().getAsJsonArray().asList().stream()).map(JsonElement::getAsJsonObject).toList();
		LongSupplier giu = () -> ds.get().stream().mapToLong(x -> trongSo(x.get("mon"), Items.IRON_PICKAXE)).sum();
		muc(ma, () -> {
			l.dat(0, 1, -15, Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
			ItemStack cup = new ItemStack(Items.IRON_PICKAXE);
			cup.setDamageValue(200);
			Thu2GiuDoLuot.them(l.a(), cup);
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.IRON_INGOT, 10));
		}, List.of(lam(() -> {
			Thu2GiuDoLuot.cam(l.a(), s -> s.is(Items.IRON_PICKAXE));
			moDaMai();
			bam(l.a(), ma, "vl");
		})), List.of(lam(() -> {
			Thu2GiuDoLuot.cam(l.a(), ItemStack::isEmpty);
			moDaMai();
			JsonObject x = ds.get().getFirst();
			int can = Json2.nguyen(x, "can", 0), tra = Json2.nguyen(x, "tra", 0);
			long gio = l.a().getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) - x.get("tu").getAsLong();
			KhungCoChe k = Thu2GiuDoLuot.cc(ma);
			// công thợ đã làm thì mất đúng phần sắt ấy: đó là luật của trạm, không phải mất đồ
			l.hao(ma).addProperty("thoi sat", tra - CcTramSuaDo.hoanLai(tra, can, CcTramSuaDo.daSua(gio, k.nguyen("do_ben_moi_phut", 80), can)));
			bam(l.a(), ma, "lay:0");
		})), () -> dem("cup sat", l.coMon(Items.IRON_PICKAXE) + giu.getAsLong(), "thoi sat", l.coMon(Items.IRON_INGOT) + ds.get().stream().mapToLong(x -> Json2.nguyen(x, "tra", 0)).sum()), giu);
	}

	// ---------- 16. Tuyến goòng ----------
	private void goong() {
		String ma = "tuyen_goong_cho_hang_giua";
		LongSupplier giu = () -> cacDong(so(ma, "tuyen")).stream().filter(t -> t.has("hang")).flatMap(t -> t.getAsJsonArray("hang").asList().stream()).mapToLong(x -> trongSo(x, Items.COBBLESTONE)).sum();
		muc(ma, () -> {
			for (int x : new int[] {-15, -10}) l.dat(x, 1, -5, Blocks.BARREL.defaultBlockState());
			thung(-15, 1, -5).clearContent();
			for (int i = 0; i < 8; i++) thung(-15, 1, -5).setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			for (int i = 0; i < 27; i++) thung(-10, 1, -5).setItem(i, new ItemStack(Items.DIRT, 64)); // trạm nhận đầy nên hàng nằm lại trên goòng, tức là trong sổ
		}, List.of(lam(() -> {
			for (String tram : List.of("a", "b")) {
				int x = tram.equals("a") ? -15 : -10;
				l.dua(l.a(), x, -3);
				l.nhin(l.a(), Vec3.atCenterOf(l.o(x, 1, -5)));
				bam(l.a(), ma, tram);
			}
		}), lam(() -> {
			l.dua(l.a(), -15, -3);
			bam(l.a(), ma, "gui");
		})), List.of(new Buoc(() -> cacDong(so(ma, "tuyen")).stream().allMatch(t -> !t.has("den") || l.w.getGameTime() >= t.get("den").getAsLong()), () -> {
			l.dua(l.a(), -10, -3);
			bam(l.a(), ma, "do");
		})), () -> dem("da cuoi", l.coMon(Items.COBBLESTONE) + trongThung(thung(-15, 1, -5), Items.COBBLESTONE) + trongThung(thung(-10, 1, -5), Items.COBBLESTONE) + giu.getAsLong()), giu);
	}

	// ---------- 17. Xưởng gia công ----------
	private void xuong() {
		String ma = "xuong_gia_cong_theo_gio";
		LongSupplier lo = () -> {
			long n = 0;
			for (int i = 0; i < 3; i++) if (CcXuongGiaCongTheoGio.doc(Thu2GiuDoLuot.cc(ma), l.a(), "xong" + i) > 0) n++;
			return n;
		};
		// một mẻ là 32 thỏi đồng và 16 than ra 3 Đồng Ấn: quy cả ba dạng về thỏi đồng và than
		muc(ma, () -> {
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.COPPER_INGOT, 32));
			Thu2GiuDoLuot.them(l.a(), new ItemStack(Items.COAL, 16));
		}, List.of(lam(() -> bam(l.a(), ma, "me:dong"))), List.of(lam(() -> {
			CcXuongGiaCongTheoGio.ghi(Thu2GiuDoLuot.cc(ma), l.a(), "xong0", System.currentTimeMillis() / 1000 - 5); // mẻ thật 20 phút: vặn giờ xong về quá khứ rồi lấy bằng nút thật
			bam(l.a(), ma, "lay:0");
		})), () -> {
			long me = lo.getAsLong() * 3 + NguyenLieu.co(l.a(), "dong_an");
			return dem("dong", l.coMon(Items.COPPER_INGOT) + me * 32 / 3, "than", l.coMon(Items.COAL) + me * 16 / 3);
		}, lo);
	}
}
