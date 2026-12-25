package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.NgayChoi;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

/** Tự kiểm G8 (bậc theo người, túi nhập hội) và /dokho datlai: lệnh console /quantri-tukiem-kho trên server thử, log dòng [TuKiem]. */
final class TuKiemKho {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final BlockPos CHO = new BlockPos(8, 250, 8);
	private static boolean dangCho;
	private static int dat;
	private static int hong;

	private final MinecraftServer s;
	private final ServerLevel w;

	private TuKiemKho(MinecraftServer s) {
		this.s = s;
		this.w = s.overworld();
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem-kho").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null) return 0;
			c.getSource().getServer().overworld().setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, true);
			dangCho = true;
			c.getSource().sendSuccess(() -> Component.literal("da hen gio, xem log [TuKiem]"), false);
			return 1;
		}));
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (!dangCho || !sv.overworld().isPositionEntityTicking(CHO)) return;
			dangCho = false;
			new TuKiemKho(sv).chay();
		});
	}

	/** Người giả nhận sát thương và ghi lại tin gửi cho mình. */
	private static final class Nguoi extends FakePlayer {
		final List<Component> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c);
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	@SuppressWarnings("unchecked")
	private static void ngay(Nguoi p, int n) throws Exception {
		Field f = NgayChoi.class.getDeclaredField("SO");
		f.setAccessible(true);
		((Map<UUID, Integer>) f.get(null)).put(p.getUUID(), n);
	}

	private void chay() {
		dat = 0;
		hong = 0;
		boolean g7 = CongTac.bat("g7"), g8 = CongTac.bat("g8"), tui = CongTac.bat("g8.tui");
		CongTac.dat("g7", true);
		CongTac.dat("g8", true);
		CongTac.dat("g8.tui", true);
		try {
			soHoc();
			theoNguoi();
			datLai();
			tuiNhapHoi();
		} catch (Throwable e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG: nem loi", e);
		} finally {
			CongTac.dat("g7", g7);
			CongTac.dat("g8", g8);
			CongTac.dat("g8.tui", tui);
			DoKho.epBac(0);
			w.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(CHO).inflate(30), e -> !(e instanceof net.minecraft.world.entity.player.Player))
				.forEach(net.minecraft.world.entity.Entity::discard);
			w.setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, false);
		}
		Bridge.LOG.info("[TuKiem] XONG: {} dat, {} HONG", dat, hong);
	}

	private void soHoc() {
		int lech = 0, qua = 0;
		for (long seed = 0; seed < 1000; seed++) {
			long hat = seed * 0x5DEECE66DL + w.getSeed();
			for (int d = 0; d <= 60; d++) {
				int tg = DoKho.tinhBac(d, 0, hat);
				if (DoKho.bacRieng(tg, d, hat) != tg) lech++;
				if (DoKho.bacRieng(tg, d / 2, hat) > tg || DoKho.bacRieng(tg, 1000, hat) > tg) qua++;
			}
		}
		kiem("1000 seed x ngay 0-60: co mat du thi bac rieng = bac the gioi", lech == 0 && qua == 0, "lech " + lech + ", vuot " + qua);
		long seed = w.getSeed();
		long len3 = DoKho.ngayLen(seed, 3);
		kiem("so ngay con lai tinh theo ca hai", DoKho.conLaiRieng(100, len3, seed) == DoKho.soNgay(seed, 3) && DoKho.conLaiRieng(len3, 100, seed) == DoKho.soNgay(seed, 3)
			&& DoKho.conLaiRieng(999, 999, seed) == 0, DoKho.conLaiRieng(100, len3, seed));
	}

	private void theoNguoi() throws Exception {
		long seed = w.getSeed();
		Nguoi moi = new Nguoi(w, "MoiToi");
		Nguoi cu = new Nguoi(w, "NguoiCu");
		ngay(moi, 0);
		ngay(cu, 999);
		DoKho.epBacTheGioi(10);
		kiem("bac rieng: moi = 0, cu = the gioi", DoKho.bacCua(moi) == 0 && DoKho.bacCua(cu) == 10, DoKho.bacCua(moi) + " / " + DoKho.bacCua(cu));
		Nguoi giua = new Nguoi(w, "OGiua");
		ngay(giua, (int) DoKho.ngayLen(seed, 3));
		kiem("bac rieng theo so ngay co mat", DoKho.bacCua(giua) == 3, DoKho.bacCua(giua));
		@SuppressWarnings("unchecked")
		var chung = (java.util.function.ToIntFunction<net.minecraft.server.level.ServerPlayer>) net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().get("dqquantri:bacCua");
		kiem("mod khac hoi bac qua ObjectShare dqquantri:bacCua", chung != null && chung.applyAsInt(giua) == 3 && chung.applyAsInt(moi) == 0, chung);
		Mob q = EntityTypes.CREEPER.create(w, EntitySpawnReason.COMMAND);
		q.setPos(CHO.getX() + 2.5, CHO.getY() + 1, CHO.getZ() + 0.5);
		var nguon = w.damageSources();
		float nhanMoi = SatThuong.tinh(moi, nguon.mobAttack(q), 10), nhanCu = SatThuong.tinh(cu, nguon.mobAttack(q), 10);
		kiem("quai danh: nguoi moi 10, nguoi cu 14", nhanMoi == 10 && Math.abs(nhanCu - 14) < 0.001, nhanMoi + " / " + nhanCu);
		float gayMoi = SatThuong.tinh(q, nguon.playerAttack(moi), 10), gayCu = SatThuong.tinh(q, nguon.playerAttack(cu), 10);
		kiem("danh quai: nguoi moi 10, nguoi cu 7,5", gayMoi == 10 && Math.abs(gayCu - 7.5) < 0.001, gayMoi + " / " + gayCu);
		// đòn thật qua mixin, không chỉ gọi hàm tính
		float a = moi.getHealth();
		moi.hurtServer(w, nguon.mobAttack(q), 4);
		a -= moi.getHealth();
		float b = cu.getHealth();
		cu.hurtServer(w, nguon.mobAttack(q), 4);
		b -= cu.getHealth();
		kiem("don that: nguoi cu mat gap 1,4", a > 0 && Math.abs(b / a - 1.4) < 0.01, a + " / " + b);
		q.addTag(SatThuong.TU_SPAWNER);
		kiem("quai tu long khong doi", SatThuong.tinh(cu, nguon.mobAttack(q), 10) == 10 && SatThuong.tinh(q, nguon.playerAttack(cu), 10) == 10, "");

		String dongMoi = DoKho.dongCuaToi(moi), dongCu = DoKho.dongCuaToi(cu);
		kiem("Cua toi: hien bac cua nguoi doc", dongMoi.contains("bậc 0/10 (bậc thế giới: 10)") && dongCu.contains("bậc 10/10"), dongMoi);

		DoKho.baoRieng(List.of(moi, cu));
		kiem("lan dau thay ai thi khong bao", moi.tin.isEmpty() && cu.tin.isEmpty(), moi.tin.size() + cu.tin.size());
		ngay(moi, (int) DoKho.ngayLen(seed, 1));
		DoKho.baoRieng(List.of(moi, cu));
		DoKho.baoRieng(List.of(moi, cu));
		kiem("len bac: bao dung mot lan, dung nguoi, co dau qt:hien", moi.tin.size() == 1 && cu.tin.isEmpty() && moi.tin.getFirst().getString().contains("bậc 1/10")
			&& CleanChat.SHOW.equals(moi.tin.getFirst().getStyle().getInsertion()), moi.tin.stream().map(Component::getString).toList());

		CongTac.dat("g8", false);
		kiem("tat g8: ai cung bac the gioi", DoKho.bacCua(moi) == 10 && Math.abs(SatThuong.tinh(moi, nguon.mobAttack(EntityTypes.HUSK.create(w, EntitySpawnReason.COMMAND)), 10) - 14) < 0.001, DoKho.bacCua(moi));
		CongTac.dat("g8", true);
		ngay(moi, 0);
		ngay(cu, 0);
		ngay(giua, 0);
	}

	private void datLai() throws Exception {
		Path tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dokho.json");
		Path truoc = tep.resolveSibling("dokho.json.truoc");
		String goc = Files.readString(tep);
		byte[] truocGoc = Files.exists(truoc) ? Files.readAllBytes(truoc) : null;
		var nguon = s.createCommandSourceStack().withSuppressedOutput();
		try {
			long homNay = Math.floorDiv(w.getOverworldClockTime(), 24000L);
			s.getCommands().performPrefixedCommand(nguon, "dokho datlai");
			kiem("datlai khong kem so: khong doi gi", Files.readString(tep).equals(goc), Files.readString(tep));
			s.getCommands().performPrefixedCommand(nguon, "dokho datlai 14");
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			int ky = DoKho.tinhBac(14, 0, w.getSeed());
			kiem("datlai 14: moc = hom nay - 14, bac da bao = bac", o.get("moc").getAsLong() == homNay - 14 && o.get("bac").getAsInt() == ky && DoKho.bac() == ky && ky >= 2,
				o + " hom nay " + homNay);
			kiem("moc cu nam o dokho.json.truoc", Files.readString(truoc).equals(goc), Files.readString(truoc));
			CongTac.dat("g7", false);
			s.getCommands().performPrefixedCommand(nguon, "dokho datlai 3");
			kiem("tat g7: datlai kem so khong lam gi", JsonParser.parseString(Files.readString(tep)).getAsJsonObject().get("moc").getAsLong() == homNay - 14, "");
			s.getCommands().performPrefixedCommand(nguon, "dokho datlai");
			kiem("tat g7: datlai nhu cu (ve hom nay)", JsonParser.parseString(Files.readString(tep)).getAsJsonObject().get("moc").getAsLong() == homNay && DoKho.bac() == 0, Files.readString(tep));
			CongTac.dat("g7", true);
			String d = DoKho.deNghi(100, 0, w.getSeed(), 345_600);
			kiem("de nghi: 4,8 gio la 14 ngay", d.contains("4,8 giờ") && d.endsWith("datlai 14"), d);
		} finally {
			Files.writeString(tep, goc);
			if (truocGoc == null) Files.deleteIfExists(truoc);
			else Files.write(truoc, truocGoc);
			DoKho.mo(s);
		}
	}

	private static int dem(Nguoi p, String ma) {
		var mon = BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse(ma)).orElse(Items.AIR);
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(mon)) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private void tuiNhapHoi() {
		kiem("doc so du an: chuong 1 chua xong / da xong", !TuiNhapHoi.daQuaChuong1("{\"chuong\":1,\"kyQuan\":false}") && TuiNhapHoi.daQuaChuong1("{\"chuong\":2}")
			&& !TuiNhapHoi.daQuaChuong1("{}"), "");
		long tu = TuiNhapHoi.tu;
		long nay = System.currentTimeMillis();
		kiem("moc 3 tuan", tu > 0 && !TuiNhapHoi.daToiLuc(tu + 1000) && TuiNhapHoi.daToiLuc(tu + TuiNhapHoi.BA_TUAN_MS) && nay >= tu, tu);

		Nguoi p = new Nguoi(w, "BanMoi");
		kiem("moi toi: duoc nhan", TuiNhapHoi.canPhat(p), "");
		TuiNhapHoi.phat(p);
		StringBuilder thay = new StringBuilder();
		boolean du = true;
		for (String ma : new String[] {"minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:iron_sword",
			"minecraft:iron_pickaxe", "minecraft:iron_axe", "minecraft:iron_shovel", "travelersbackpack:standard", "minecraft:cooked_beef", "waystones:warp_stone"}) {
			int n = dem(p, ma);
			du &= n == (ma.endsWith("cooked_beef") ? 32 : 1);
			thay.append(ma).append('=').append(n).append(' ');
		}
		kiem("tui du mon", du, thay);
		kiem("chi mot lan", !TuiNhapHoi.canPhat(p) && p.entityTags().contains(TuiNhapHoi.THE), p.entityTags());

		Nguoi lau = new Nguoi(w, "ChoiLau");
		lau.getStats().setValue(lau, Stats.CUSTOM.get(Stats.PLAY_TIME), TuiNhapHoi.MOT_GIO);
		kiem("du 1 gio choi: khong nhan", !TuiNhapHoi.canPhat(lau), "");

		Nguoi day = new Nguoi(w, "TuiDay");
		for (int i = 0; i < 36; i++) day.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		TuiNhapHoi.phat(day);
		var roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(8), e -> true);
		kiem("tui day: roi duoi chan, chi nguoi do nhat duoc", roi.size() == 11 && roi.stream().allMatch(e -> nhatDuoc(e, day, p)), roi.size() + " mon");
		roi.forEach(ItemEntity::discard);
	}

	/** Thử nhặt thật: người khác chạm vào không được, chủ nhân (sau khi dọn một ô) thì được. */
	private static boolean nhatDuoc(ItemEntity e, Nguoi chu, Nguoi khac) {
		e.setNoPickUpDelay();
		var mon = e.getItem().getItem();
		int truoc = khac.getInventory().countItem(mon);
		e.playerTouch(khac);
		if (e.isRemoved() || khac.getInventory().countItem(mon) != truoc) return false;
		chu.getInventory().setItem(0, ItemStack.EMPTY);
		e.playerTouch(chu);
		return chu.getInventory().getItem(0).is(mon);
	}
}
