package quantri;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import quantri.mixin.PlayerListAccessor;

/** Ca tự kiểm cho: độ khó 4-6 ngày, lệnh người chơi, kho đồ, kinh nghiệm boss, quái phá căn cứ, bản đồ. */
final class TuKiemMoi {
	private static final BlockPos CHO = new BlockPos(8, 250, 8);
	private static final BlockPos NGOAI = new BlockPos(8, 250, 170);

	private final ServerLevel w;

	TuKiemMoi(ServerLevel w) {
		this.w = w;
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		TuKiem.kiem(ten, ok, thay);
	}

	private static final class Nguoi extends FakePlayer {
		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5);
			attackStrengthTicker = 1000;
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}
	}

	// ---------- Độ khó ----------
	static void doKho(ServerLevel w) {
		long seed = w.getSeed();
		var thay = new java.util.TreeSet<Integer>();
		boolean trongKhoang = true, moc = true, khacSeed = false;
		for (int i = 0; i < 10; i++) {
			int n = DoKho.soNgay(seed, i);
			thay.add(n);
			trongKhoang &= n >= 4 && n <= 6 && n == DoKho.soNgay(seed, i);
			khacSeed |= n != DoKho.soNgay(seed + 1, i);
			long len = DoKho.ngayLen(seed, i + 1);
			moc &= DoKho.tinhBac(len - 1, 0, seed) == i && DoKho.tinhBac(len, 0, seed) == i + 1 && DoKho.tinhBac(len + 100, 100, seed) == i + 1
				&& DoKho.conLai(len - 1, 0, seed) == 1 && DoKho.conLai(len - n, 0, seed) == n;
		}
		kiem("moi bac dai 4-6 ngay, co dinh theo seed", trongKhoang && khacSeed && thay.size() > 1, thay);
		kiem("moc len bac va so ngay con lai", moc && DoKho.tinhBac(999, 0, seed) == 10 && DoKho.tinhBac(3, 50, seed) == 0 && DoKho.conLai(999, 0, seed) == 0, DoKho.ngayLen(seed, 10));
	}

	// ---------- Lệnh người chơi ----------
	private static void go(Nguoi p, String lenh) throws Exception {
		Method m = ServerGamePacketListenerImpl.class.getDeclaredMethod("performUnsignedChatCommand", String.class);
		m.setAccessible(true);
		m.invoke(p.connection, lenh);
	}

	void lenhNguoiChoi() throws Exception {
		var s = w.getServer();
		Nguoi p = new Nguoi(w, "KiemA"), q = new Nguoi(w, "KiemB");
		var cu = LenhNguoiChoi.dsNguoi;
		LenhNguoiChoi.dsNguoi = x -> List.of(p, q);
		var bang = s.getScoreboard();
		var co = bang.addObjective("kiemlenh", ObjectiveCriteria.TRIGGER, net.minecraft.network.chat.Component.literal("kiemlenh"), ObjectiveCriteria.RenderType.INTEGER, false, null);
		var trim = bang.getObjective("Set_Trim");
		boolean taoTrim = trim == null;
		if (taoTrim) trim = bang.addObjective("Set_Trim", ObjectiveCriteria.TRIGGER, net.minecraft.network.chat.Component.literal("Set_Trim"), ObjectiveCriteria.RenderType.INTEGER, false, null);
		try {
			BlockPos dich = CHO.offset(6, 0, 6);
			w.setBlock(dich.below(), Blocks.STONE.defaultBlockState(), 2);
			q.setPos(dich.getX() + 0.5, dich.getY(), dich.getZ() + 0.5);
			Vec3 dau = p.position();
			for (String xau : new String[] {"tp @a", "tp @s", "tp KiemB KiemA", "tp 0 100 0", "tp KiemA", "tp KiemB 0 0 0", "minecraft:tp KiemB", "teleport KiemB", "execute as @s run tp KiemB", "tp KiemKhongCo", "tp"}) {
				go(p, xau);
				kiem("khong duoc: " + xau, p.position().equals(dau), p.position());
			}
			for (var muc : List.of(co, trim)) {
				bang.getOrCreatePlayerScore(p, muc).set(0);
				bang.getOrCreatePlayerScore(p, muc).unlock();
			}
			go(p, "trigger kiemlenh");
			kiem("lenh ngoai danh sach bi chan (trigger la)", bang.getOrCreatePlayerScore(p, co).get() == 0, bang.getOrCreatePlayerScore(p, co).get());
			go(p, "trigger Set_Trim");
			kiem("lenh hop thoai tu gui van chay (trigger Set_Trim)", bang.getOrCreatePlayerScore(p, trim).get() == 1, bang.getOrCreatePlayerScore(p, trim).get());
			kiem("danh sach chua lai", LenhNguoiChoi.duocChua("trigger elkonia.sigvar_face") && LenhNguoiChoi.duocChua("arcana specialEvent action z_yes") && LenhNguoiChoi.duocChua("wits") && !LenhNguoiChoi.duocChua("wits x") && !LenhNguoiChoi.duocChua("boss") && !LenhNguoiChoi.duocChua("msg KiemB hi")
				&& !LenhNguoiChoi.duocChua("trigger x") && !LenhNguoiChoi.duocChua("arcana boss teleport KiemB"), "");
			go(p, "tp kiemb");
			kiem("tp toi nguoi khac", p.position().distanceTo(q.position()) < 0.01 && p.fallDistance == 0, p.position());
			// đích kẹt trong khe: phải ra chỗ đứng lọt
			w.setBlock(dich.above(), Blocks.STONE.defaultBlockState(), 2);
			p.setPos(dau);
			go(p, "tp KiemB");
			kiem("tp khong ket tuong", !p.position().equals(dau) && w.noCollision(p, p.getBoundingBox().deflate(1e-6)), p.position());
			w.setBlock(dich.above(), Blocks.AIR.defaultBlockState(), 2);
			w.setBlock(dich.below(), Blocks.AIR.defaultBlockState(), 2);

			kiem("goi y ten", LenhNguoiChoi.goiY(p, "/tp Kie").getList().stream().map(x -> x.getText()).toList().equals(List.of("KiemB")) && LenhNguoiChoi.goiY(p, "/gamemode ").isEmpty() && LenhNguoiChoi.goiY(p, "/tp KiemB ").isEmpty(), "");
			var goi = LenhNguoiChoi.cayLenh();
			var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
			net.minecraft.network.protocol.game.ClientboundCommandsPacket.STREAM_CODEC.encode(buf, goi);
			kiem("cay lenh nguoi thuong ma hoa duoc", buf.readableBytes() > 0 && buf.readableBytes() < 80 + 16 * dqchung.LenhChoi.goiY().size(), buf.readableBytes() + " byte");
			s.getPlayerList().op(p.nameAndId());
			boolean op = LenhNguoiChoi.biHan(p);
			s.getPlayerList().deop(p.nameAndId());
			kiem("op khong bi han, bo op thi bi han", !op && LenhNguoiChoi.biHan(p), "");
			// console và function không qua gói tin của client nên giữ nguyên quyền
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "scoreboard players set KiemA kiemlenh 7");
			kiem("console chay lenh nhu thuong", bang.getOrCreatePlayerScore(ScoreHolder.forNameOnly("KiemA"), co).get() == 7, "");
		} finally {
			LenhNguoiChoi.dsNguoi = cu;
			bang.removeObjective(co);
			if (taoTrim) bang.removeObjective(trim);
		}
	}

	// ---------- Kho đồ ----------
	private static int tong(KhoDo.HoSo h, net.minecraft.world.item.Item i) {
		return h.coDo().stream().map(h::lay).filter(x -> x.is(i)).mapToInt(ItemStack::getCount).sum();
	}

	private static void xep(Nguoi p) {
		p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
		p.getInventory().setItem(12, new ItemStack(Items.COBBLESTONE, 40));
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.EMERALD, 5))));
		p.getInventory().setItem(13, shulker);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		p.getEnderChestInventory().setItem(3, new ItemStack(Items.GOLD_INGOT, 9));
	}

	void khoDo() throws Exception {
		var s = w.getServer();
		KhoDo kho = new KhoDo(s);
		Path thuMuc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/kho-luu");
		Nguoi a = new Nguoi(w, "KiemA"), b = new Nguoi(w, "KiemB");
		xep(a);
		a.experienceLevel = 30;
		b.getInventory().setItem(12, new ItemStack(Items.COBBLESTONE, 50));
		var ha = kho.mo(a.getUUID(), a);
		var hb = kho.mo(b.getUUID(), b);
		var xem = kho.xem(ha);
		var khoang = xem.getAsJsonArray("khoang");
		String chu = khoang.toString();
		kiem("xem: khoang, ma o, ruot shulker", xem.get("live").getAsBoolean() && khoang.size() >= 5 && chu.contains("\"o\":\"tui.12\"") && chu.contains("\"o\":\"giap.head\"") && chu.contains("minecraft:emerald") && chu.contains("\"doBen\":{\"con\":"), chu.length());

		var r = kho.chuyen(ha, hb, null, true);
		kiem("chuyen tat ca (truc tiep)", r.get("ok").getAsBoolean() && r.get("conLai").getAsInt() == 0 && r.get("soMon").getAsInt() == 6 && ha.coDo().isEmpty(), r);
		kiem("khong mat khong nhan doi", tong(hb, Items.COBBLESTONE) == 90 && tong(hb, Items.DIAMOND_SWORD) == 1 && tong(hb, Items.GOLD_INGOT) == 9 && hb.lay("giap.head").is(Items.DIAMOND_HELMET) && hb.lay("phu.offhand").is(Items.SHIELD) && hb.lay("ender.0").is(Items.GOLD_INGOT), tong(hb, Items.COBBLESTONE));
		kiem("chuyen kinh nghiem", a.experienceLevel == 0 && b.experienceLevel == 30, a.experienceLevel + " " + b.experienceLevel);
		kiem("ban luu co trong danh sach", kho.banLuu().getAsJsonArray("ds").get(0).getAsJsonObject().get("id").getAsString().equals(r.get("banLuu").getAsString()), "");
		var h = kho.hoanTac(r.get("banLuu").getAsString().isEmpty() ? null : com.google.gson.JsonParser.parseString(Files.readString(thuMuc.resolve(r.get("banLuu").getAsString() + ".json"))).getAsJsonObject(), ha, hb);
		kiem("hoan tac tra dung cho cu", h.get("ok").getAsBoolean() && ha.lay("tui.12").getCount() == 40 && ha.lay("giap.head").is(Items.DIAMOND_HELMET) && ha.lay("tay.0").is(Items.DIAMOND_SWORD) && ha.lay("ender.3").is(Items.GOLD_INGOT)
			&& tong(hb, Items.COBBLESTONE) == 50 && tong(ha, Items.COBBLESTONE) == 40 && a.experienceLevel == 30 && b.experienceLevel == 0, h);

		// hai chồng giống nhau bị gộp ở người nhận thì hoàn tác vẫn tách lại đúng hai ô
		Nguoi g = new Nguoi(w, "KiemG"), k = new Nguoi(w, "KiemK");
		g.getInventory().setItem(9, new ItemStack(Items.APPLE, 10));
		g.getInventory().setItem(10, new ItemStack(Items.APPLE, 20));
		var hg = kho.mo(g.getUUID(), g);
		var hk = kho.mo(k.getUUID(), k);
		var r1 = kho.chuyen(hg, hk, null, false);
		kho.hoanTac(com.google.gson.JsonParser.parseString(Files.readString(thuMuc.resolve(r1.get("banLuu").getAsString() + ".json"))).getAsJsonObject(), hg, hk);
		kiem("hoan tac giu nguyen cach chia chong", hg.lay("tui.9").getCount() == 10 && hg.lay("tui.10").getCount() == 20 && hk.coDo().isEmpty(), hg.lay("tui.9").getCount() + " " + hg.lay("tui.10").getCount());

		// người nhận đầy túi: đồ không còn chỗ phải ở lại
		for (int i = 0; i < 36; i++) b.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		b.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
		var r2 = kho.chuyen(ha, hb, List.of("tui.12", "giap.head", "phu.offhand", "tui.35"), false);
		kiem("tui day: o lai nguoi cho", r2.get("soMon").getAsInt() == 1 && r2.get("conLai").getAsInt() == 2 && tong(ha, Items.COBBLESTONE) == 40 && ha.lay("phu.offhand").is(Items.SHIELD) && hb.lay("giap.head").is(Items.DIAMOND_HELMET), r2);
		// người nhận đã bỏ món đi: không cho hoàn tác, không đổi gì
		b.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		var h2 = kho.hoanTac(r2.get("banLuu").getAsString().isEmpty() ? null : com.google.gson.JsonParser.parseString(Files.readString(thuMuc.resolve(r2.get("banLuu").getAsString() + ".json"))).getAsJsonObject(), ha, hb);
		kiem("do da thay doi: tu choi hoan tac", !h2.get("ok").getAsBoolean() && ha.lay("giap.head").isEmpty() && tong(ha, Items.COBBLESTONE) == 40, h2);
		kiem("id la bi tu choi", !kho.hoanTac("../../x").get("ok").getAsBoolean() && nem(() -> kho.mo("../../level")), "");

		// ---- ngoại tuyến: đọc và ghi playerdata ----
		Nguoi c = new Nguoi(w, "KiemC"), d = new Nguoi(w, "KiemD");
		xep(c);
		c.experienceLevel = 12;
		var luu = (PlayerListAccessor) s.getPlayerList();
		luu.quantri$luu(c);
		luu.quantri$luu(d);
		Path thu = s.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		Path fc = thu.resolve(c.getUUID() + ".dat"), fd = thu.resolve(d.getUUID() + ".dat");
		CompoundTag goc = NbtIo.readCompressed(fc, NbtAccounter.unlimitedHeap());
		goc.putString("kiemGiuNguyen", "con day");
		// một món của mod đã gỡ: không đọc được thì phải để yên
		CompoundTag la = new CompoundTag();
		la.putByte("Slot", (byte) 20);
		la.putString("id", "modda_go:mon_la");
		la.putInt("count", 2);
		goc.getListOrEmpty("Inventory").add(la);
		CompoundTag phuKien = new CompoundTag(), nhom = new CompoundTag(), mon = new CompoundTag();
		var ds = new net.minecraft.nbt.ListTag();
		mon.putInt("Slot", 0);
		mon.putString("id", "minecraft:clock");
		mon.putInt("count", 1);
		ds.add(mon);
		nhom.put("Items", ds);
		phuKien.putInt("__version", 1);
		phuKien.put("chest/necklace", nhom);
		goc.put("trinkets", phuKien);
		NbtIo.writeCompressed(goc, fc);
		var xc = kho.xem(kho.mo(c.getUUID(), null));
		kiem("doc nguoi ngoai tuyen", !xc.get("live").getAsBoolean() && xc.get("capDo").getAsInt() == 12 && xc.toString().contains("trinkets.chest/necklace#0") && xc.toString().contains("giap.head") && xc.toString().contains("ender.3"), "");
		var hc = kho.mo(c.getUUID(), null);
		var r3 = kho.chuyen(hc, kho.mo(d.getUUID(), null), null, true);
		var sauC = NbtIo.readCompressed(fc, NbtAccounter.unlimitedHeap());
		var hd = kho.mo(d.getUUID(), null);
		kiem("chuyen ngoai tuyen", r3.get("ok").getAsBoolean() && r3.get("soMon").getAsInt() == 7 && tong(hd, Items.COBBLESTONE) == 40 && tong(hd, Items.CLOCK) == 1 && hd.lay("trinkets.chest/necklace#0").is(Items.CLOCK)
			&& hd.lay("giap.head").is(Items.DIAMOND_HELMET) && hd.lay("ender.0").is(Items.GOLD_INGOT) && kho.mo(c.getUUID(), null).coDo().isEmpty() && hd.xp() > 0 && kho.mo(c.getUUID(), null).xp() == 0, r3);
		kiem("giu du lieu khac, mon la, co .bak", sauC.getStringOr("kiemGiuNguyen", "").equals("con day") && sauC.getListOrEmpty("Inventory").toString().contains("modda_go:mon_la") && Files.exists(thu.resolve(c.getUUID() + ".dat.bak")), sauC.getListOrEmpty("Inventory"));
		var h3 = kho.hoanTac(com.google.gson.JsonParser.parseString(Files.readString(thuMuc.resolve(r3.get("banLuu").getAsString() + ".json"))).getAsJsonObject(), kho.mo(c.getUUID(), null), kho.mo(d.getUUID(), null));
		kiem("hoan tac ngoai tuyen", h3.get("ok").getAsBoolean() && kho.mo(c.getUUID(), null).coDo().size() == 7 && kho.mo(d.getUUID(), null).coDo().isEmpty(), h3);
		// người chơi thật nạp lại được tệp đã sửa
		Nguoi e = new Nguoi(w, "KiemE");
		var vao = net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, s.registryAccess(), NbtIo.readCompressed(fc, NbtAccounter.unlimitedHeap()));
		e.load(vao);
		kiem("game nap lai tep da sua", e.getInventory().getItem(12).getCount() == 40 && e.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && e.experienceLevel == 12, e.experienceLevel);

		// phụ kiện của người đang chơi
		var tk = kho.mo(a.getUUID(), a);
		String o = null;
		for (var en : eu.pb4.trinkets.api.TrinketsApi.getAttachment(a).getInventories().entrySet()) {
			if (en.getValue().getContainerSize() > 0) {
				o = "trinkets." + en.getKey() + "#0";
				break;
			}
		}
		if (o != null) {
			tk.dat(o, new ItemStack(Items.CLOCK));
			var f = new Nguoi(w, "KiemF");
			var hf = kho.mo(f.getUUID(), f);
			kho.chuyen(tk, hf, List.of(o), false);
			kiem("chuyen phu kien truc tiep", tk.lay(o).isEmpty() && hf.lay(o).is(Items.CLOCK), o);
		}
		for (var n : List.of(a, b, c, d, g, k)) Files.deleteIfExists(thu.resolve(n.getUUID() + ".dat"));
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private static boolean nem(Viec v) {
		try {
			v.chay();
			return false;
		} catch (Exception e) {
			return true;
		}
	}

	// ---------- Kinh nghiệm boss ----------
	private int ha(String nbt, DamageSource nguon, Nguoi p) throws Exception {
		var tag = net.minecraft.nbt.TagParser.parseCompoundFully(nbt);
		var e = (LivingEntity) EntityType.loadEntityRecursive(tag, w, new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.COMMAND, false), x -> {
			x.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
			return x;
		});
		w.addFreshEntity(e);
		p.experienceLevel = 0;
		p.experienceProgress = 0;
		p.totalExperience = 0;
		e.hurtServer(w, w.damageSources().playerAttack(p), 1); // ghi góp sức
		e.damageCooldownTime = 0;
		e.die(nguon);
		e.discard();
		return p.totalExperience;
	}

	void xpBoss() throws Exception {
		Nguoi p = new Nguoi(w, "KiemX");
		var danh = w.damageSources().playerAttack(p);
		int wither = ha("{id:'minecraft:wither',NoAI:1b}", danh, p), lanHai = ha("{id:'minecraft:wither',NoAI:1b}", danh, p);
		// máu thật của wither tuỳ cân bằng và độ khó nên chỉ chặn hai đầu
		kiem("boss thuong kinh nghiem moi lan ha", wither >= TimBoss.kinhNghiem(2, 300) && wither <= TimBoss.kinhNghiem(2, 2000) && lanHai == wither, wither + " " + lanHai);
		int kill = ha("{id:'minecraft:wither',NoAI:1b}", w.damageSources().genericKill(), p);
		int dq = ha("{id:'minecraft:husk',NoAI:1b,Tags:['dqboss.pharaoh']}", danh, p);
		int thuong = ha("{id:'minecraft:zombie',NoAI:1b}", danh, p);
		kiem("khong thuong: /kill, boss cua dqboss, quai thuong", kill == 0 && dq == 0 && thuong == 0, kill + " " + dq + " " + thuong);
		TimBoss.quen(p.getUUID());
	}

	// ---------- Quái phá căn cứ ----------
	private <T extends Entity> T dat(EntityType<T> loai, double x, double y, double z) {
		T e = loai.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(x, y, z, 0, 0);
		return e;
	}

	/** Lấp khối đá quanh tâm, chạy việc, đếm số khối bị đổi. */
	private int pha(BlockPos o, int ban, Block khoi, Viec viec) throws Exception {
		var vung = BlockPos.betweenClosed(o.offset(-ban, -ban, -ban), o.offset(ban, ban, ban));
		for (BlockPos p : vung) w.setBlock(p, khoi.defaultBlockState(), 2);
		viec.chay();
		int doi = 0;
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-ban, -ban, -ban), o.offset(ban, ban, ban))) if (!w.getBlockState(p).is(khoi)) doi++;
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-ban, -ban, -ban), o.offset(ban, ban, ban))) w.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
		w.getEntities((Entity) null, new AABB(o).inflate(24), x -> !(x instanceof Player)).forEach(Entity::discard);
		return doi;
	}

	/** Chạy cùng một ca ở trong và ngoài căn cứ: trong phải nguyên vẹn, ngoài phải bị phá (để chắc ca kiểm có tác dụng). */
	private void caHaiNoi(String ten, int ban, Block khoi, java.util.function.Function<BlockPos, Viec> viec) throws Exception {
		BlockPos trong = CHO.offset(0, 12, 0), ngoai = NGOAI.offset(0, 12, 0);
		int a = pha(trong, ban, khoi, viec.apply(trong));
		int b = pha(ngoai, ban, khoi, viec.apply(ngoai));
		kiem(ten + ": trong can cu nguyen ven, ngoai thi pha", a == 0 && b > 0, "trong " + a + ", ngoai " + b);
	}

	private void tick(Entity e, int lan) {
		for (int i = 0; i < lan && !e.isRemoved(); i++) w.tickNonPassenger(e);
	}

	private static net.minecraft.world.entity.ai.goal.Goal mucTieu(Mob m, String ten) throws Exception {
		var f = Mob.class.getDeclaredField("goalSelector");
		f.setAccessible(true);
		return ((net.minecraft.world.entity.ai.goal.GoalSelector) f.get(m)).getAvailableGoals().stream().map(g -> g.getGoal())
			.filter(g -> g.getClass().getSimpleName().equals(ten)).findFirst().orElseThrow();
	}

	void quaiPha() throws Exception {
		w.setChunkForced(NGOAI.getX() >> 4, NGOAI.getZ() >> 4, true);
		w.getChunk(NGOAI);
		caHaiNoi("creeper tich dien", 3, Blocks.DIRT, o -> () -> {
			var c = dat(EntityTypes.CREEPER, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
			var t = net.minecraft.nbt.TagParser.parseCompoundFully("{powered:1b,Fuse:5s,ignited:1b}");
			c.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, w.registryAccess(), t));
			c.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
			w.addFreshEntity(c);
			tick(c, 80);
		});
		// đạn thật bay vào khối đá
		for (String loai : new String[] {"fireball", "wither_skull", "small_fireball"}) {
			caHaiNoi("dan " + loai + " (ghast, wither, blaze)", 2, loai.equals("small_fireball") ? Blocks.OAK_PLANKS : Blocks.DIRT, o -> () -> {
				var chu = loai.equals("fireball") ? EntityTypes.GHAST : loai.equals("wither_skull") ? EntityTypes.WITHER : EntityTypes.BLAZE;
				var ai = (LivingEntity) dat(chu, o.getX() + 0.5, o.getY() + 8, o.getZ() + 0.5);
				Entity d = dat(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("minecraft:" + loai)), o.getX() + 0.5, o.getY() + 4.5, o.getZ() + 0.5);
				((net.minecraft.world.entity.projectile.Projectile) d).setOwner(ai);
				d.setDeltaMovement(0, -0.8, 0);
				w.addFreshEntity(ai);
				w.addFreshEntity(d);
				for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, 2, -2), o.offset(2, 2, 2))) w.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
				tick(d, 20);
				if (loai.equals("small_fireball") && w.getBlockState(o.above(3)).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
			});
		}
		caHaiNoi("wither vo khoi quanh minh", 3, Blocks.STONE, o -> () -> {
			var x = dat(EntityTypes.WITHER, o.getX() + 0.5, o.getY() - 1, o.getZ() + 0.5);
			var f = x.getClass().getDeclaredField("destroyBlocksTick");
			f.setAccessible(true);
			f.setInt(x, 2);
			tick(x, 4);
		});
		caHaiNoi("rong ender cay xuyen khoi", 4, Blocks.STONE, o -> () -> {
			var x = dat(EntityTypes.ENDER_DRAGON, o.getX() + 0.5, o.getY() - 2, o.getZ() + 0.5);
			tick(x, 5);
		});
		caHaiNoi("silverfish chui vao da", 2, Blocks.STONE, o -> () -> {
			var x = dat(EntityTypes.SILVERFISH, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
			var m = mucTieu(x, "SilverfishMergeWithStoneGoal");
			Entity cu = VungBaoVe.tac(x);
			try {
				// canUse cũng đúng khi mục tiêu chỉ định đi dạo: bỏ lượt đó và thử tiếp tới khi con vật chui vào đá
				for (int i = 0; i < 4000 && !x.isRemoved(); i++) {
					if (m.canUse()) {
						m.start();
						if (!x.isRemoved()) m.stop();
					}
				}
			} finally {
				VungBaoVe.xong(cu);
			}
		});
		caHaiNoi("zombie pha cua (go khoi)", 1, Blocks.OAK_PLANKS, o -> () -> {
			var x = dat(EntityTypes.ZOMBIE, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
			Entity cu = VungBaoVe.tac(x);
			try {
				w.removeBlock(o, false);
			} finally {
				VungBaoVe.xong(cu);
			}
		});
		var loaiMod = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
		for (String ten : new String[] {"mutant_creeper", "mutant_zombie", "mutant_skeleton", "mutant_enderman"}) {
			var loai = loaiMod.getOptional(net.minecraft.resources.Identifier.parse("mutantmonsters:" + ten));
			if (loai.isEmpty()) {
				kiem(ten + " co trong bo mod", false, "khong thay");
				continue;
			}
			caHaiNoi(ten + " gay no", 3, Blocks.DIRT, o -> () -> {
				var x = dat(loai.get(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
				w.explode(x, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 4, false, net.minecraft.world.level.Level.ExplosionInteraction.MOB);
			});
		}
		w.setChunkForced(NGOAI.getX() >> 4, NGOAI.getZ() >> 4, false);
	}

	// ---------- Bản đồ nền (/quantri-tukiem bando) ----------
	private static String phanTram(int dung, int tong) {
		return String.format(java.util.Locale.ROOT, "%d/%d = %.2f %%", dung, tong, 100.0 * dung / tong);
	}

	static void banDoNen(net.minecraft.server.MinecraftServer s) {
		var so = com.google.gson.JsonParser.parseString("{\"xay\":[{\"id\":1,\"ten\":\"Tháp\",\"chieu\":\"minecraft:overworld\",\"hop\":[-10,60,3000,-1,90,3011],\"xong\":true},"
			+ "{\"id\":2,\"ten\":\"Dở\",\"chieu\":\"minecraft:overworld\",\"hop\":[0,0,0,1,1,1]}]}").getAsJsonObject();
		var xong = BanDo.docKhanhThanh(so);
		kiem("cong trinh khanh thanh len ban do, cai dang do thi khong", xong.size() == 1 && xong.getFirst().get("x").getAsInt() == -6 && xong.getFirst().get("z").getAsInt() == 3005
			&& xong.getFirst().get("ten").getAsString().equals("Tháp") && BanDo.docKhanhThanh(new com.google.gson.JsonObject()).isEmpty(), xong);
		var kq = BanDo.docKyQuan(com.google.gson.JsonParser.parseString("{\"kyQuanXong\":[\"Tháp Mây\"],\"diaDiem\":{\"bang\":{\"chieu\":\"minecraft:overworld\",\"x\":5,\"y\":70,\"z\":-8}}}").getAsJsonObject());
		kiem("Ky Quan xong: ten va cho dat Bang len ban do; chua xong thi trong", kq.get("ten").toString().equals("[\"Tháp Mây\"]") && kq.get("x").getAsInt() == 5
			&& kq.get("z").getAsInt() == -8 && BanDo.docKyQuan(so).size() == 0 && BanDo.docKyQuan(com.google.gson.JsonParser.parseString("{\"kyQuanXong\":[],\"diaDiem\":{\"bang\":null}}").getAsJsonObject()).size() == 0, kq);
		for (var chieu : List.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END)) {
			try {
				motChieu(new OBanDo.Chieu(s.getLevel(chieu)));
			} catch (Throwable e) {
				kiem("ban do " + chieu.identifier(), false, e);
				Bridge.LOG.error("[TuKiem] ban do", e);
			}
		}
		moBanDo(s);
		var biome = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
		for (String ten : new String[] {"plains", "deep_dark", "mushroom_fields", "nether_wastes"}) {
			var ds = Nhiet.quai(biome.get(net.minecraft.resources.Identifier.withDefaultNamespace(ten)).orElseThrow());
			Bridge.LOG.info("[TuKiem] quai {}: {}", ten, ds.stream().map(e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.value().type()).getPath() + ":" + e.weight()).toList());
			if (ten.equals("plains")) kiem("plains co danh sach quai", ds.size() >= 6, ds.size() + " loai");
		}
	}

	/** Biome tính ở luồng khác phải trùng biome của chunk đã sinh; đo luôn tốc độ và độ lệch độ cao. */
	/** Công tắc bandomo: tắt sẵn; mở thì ô chưa ai tới có biome, vẫn mang dấu "chưa tới", và không kể chỗ chết. */
	private static void moBanDo(net.minecraft.server.MinecraftServer s) {
		kiem("cong tac bandomo tat san", !dqchung.CongTac.bat("bandomo"), "");
		var nen = new OBanDo(Runnable::run, () -> {}, new DaToi(java.nio.file.Path.of("khong-co-datoi.json")));
		var c = new OBanDo.Chieu(s.overworld());
		var che = nen.xem(c, 64, 500, 500, true, false);
		nen.xem(c, 64, 500, 500, true, true); // luồng chạy tại chỗ: lượt đầu xếp hàng và tính luôn
		var mo = nen.xem(c, 64, 500, 500, true, true);
		kiem("ban do cong khai: o chua ai toi trong khi tat, co biome khi bat bandomo", che.getAsJsonArray("pal").isEmpty() && mo.has("pal") && !mo.getAsJsonArray("pal").isEmpty(), che);
		kiem("ban do mo: vung da toi xet truoc, bo manh quang, khong chep danh sach bi cat; tat thi nhu cu",
			BanDo.xepHang(8000, true, true) < BanDo.xepHang(10, true, false) && BanDo.xepHang(10, false, false) == 10
			&& BanDo.boKhiMo("formationsnether:ore_shard") && !BanDo.boKhiMo("minecraft:fortress")
			&& !BanDo.chepCu(true, true) && BanDo.chepCu(true, false) && BanDo.chepCu(false, true), "");
		var dong = com.google.gson.JsonParser.parseString("[[0,0,0,0,0,3],[1,1,0,0,2.5,4]]").getAsJsonArray();
		var sach = Nhiet.boChet(dong);
		kiem("ban do mo khong ke cho chet, khong sua mang goc", sach.toString().equals("[[1,1,0,0,2.5,0]]") && dong.get(0).getAsJsonArray().get(5).getAsInt() == 3, sach);
	}

	private static void motChieu(OBanDo.Chieu c) throws Exception {
		var rnd = new java.util.Random(14);
		var chunk = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
		for (int i = 0; i < 40; i++) chunk.add(new net.minecraft.world.level.ChunkPos(rnd.nextInt(500) - 250, rnd.nextInt(500) - 250));
		// một luồng tính ô liên tục trong lúc server sinh chunk: hỏng an toàn luồng thì lộ ở đây
		var dung = new java.util.concurrent.atomic.AtomicBoolean();
		var loi = new java.util.concurrent.atomic.AtomicReference<Throwable>();
		var soO = new java.util.concurrent.atomic.AtomicInteger();
		Thread nen = new Thread(() -> {
			try {
				while (!dung.get()) OBanDo.tinh(c, 16, soO.getAndIncrement() % 8 - 4, 0, () -> {});
			} catch (Throwable e) {
				loi.set(e);
			}
		});
		nen.start();
		long t0 = System.nanoTime();
		for (var p : chunk) c.w.getChunk(p.x(), p.z());
		long sinh = System.nanoTime() - t0;
		dung.set(true);
		nen.join(120_000);
		kiem(c.id + " luong nen chay song song voi sinh chunk khong loi", loi.get() == null, soO.get() + " o, sinh 40 chunk " + sinh / 1_000_000 + " ms" + (loi.get() == null ? "" : " " + loi.get()));

		int n = 1000;
		var diem = new BlockPos[n];
		var tinh = new String[n];
		var goc = new String[40];
		var loi2 = new java.util.concurrent.atomic.AtomicReference<Throwable>();
		Thread t = new Thread(() -> {
			try {
				var bo = c.boPhanGiai();
				var r = new java.util.Random(7);
				for (int i = 0; i < n; i++) {
					var p = chunk.get(i % 40);
					int x = p.getMinBlockX() + r.nextInt(16), z = p.getMinBlockZ() + r.nextInt(16);
					int y = c.id.endsWith("the_end") ? 64 : c.yBiome(c.caoMau(x & ~15, z & ~15));
					diem[i] = new BlockPos(x, y, z);
					tinh[i] = OBanDo.ten(bo.getBiome(x, y, z));
				}
				// đúng đường của ô bản đồ: mẫu ở góc mỗi chunk
				for (int i = 0; i < 40; i++) {
					var p = chunk.get(i);
					var m = OBanDo.tinh(c, 16, Math.floorDiv(p.x(), 64), Math.floorDiv(p.z(), 64), () -> {});
					goc[i] = m.pal().get(m.biome()[Math.floorMod(p.z(), 64) * 64 + Math.floorMod(p.x(), 64)] & 255);
				}
			} catch (Throwable e) {
				loi2.set(e);
			}
		});
		t.start();
		t.join(600_000);
		if (loi2.get() != null) throw new IllegalStateException(loi2.get());
		int theoGame = 0, theoChunk = 0, oBanDo = 0;
		var khac = new java.util.HashMap<String, Integer>();
		for (int i = 0; i < n; i++) {
			BlockPos p = diem[i];
			String that = OBanDo.ten(c.w.getBiome(p));
			if (tinh[i].equals(that)) theoGame++;
			else khac.merge(tinh[i] + "->" + that, 1, Integer::sum);
			if (tinh[i].equals(OBanDo.ten(c.w.getUncachedBiome(p.getX(), p.getY(), p.getZ())))) theoChunk++;
		}
		for (int i = 0; i < 40; i++) {
			var p = chunk.get(i);
			int x = p.getMinBlockX(), z = p.getMinBlockZ(), y = c.id.endsWith("the_end") ? 64 : c.yBiome(c.caoMau(x, z));
			if (goc[i].equals(OBanDo.ten(c.w.getBiome(new BlockPos(x, y, z))))) oBanDo++;
		}
		kiem(c.id + " biome luong nen trung level.getBiome >= 99 %", theoGame >= 990, phanTram(theoGame, n) + ", trung biome tinh tu bo sinh (getUncachedBiome) " + phanTram(theoChunk, n) + ", o ban do " + phanTram(oBanDo, 40));
		if (!khac.isEmpty()) Bridge.LOG.info("[TuKiem] {} lech: {}", c.id, khac);

		// tốc độ: bỏ ô đầu cho JIT nóng
		OBanDo.tinh(c, 16, 20, 20, () -> {});
		for (int buoc : new int[] {16, 32, 64}) {
			long a = System.nanoTime();
			var m = OBanDo.tinh(c, buoc, 1, 1, () -> {});
			long b = System.nanoTime() - a;
			int co = 0, min = 32767, max = -32768;
			for (short h : m.cao()) {
				if (h == OBanDo.KHONG) continue;
				co++;
				min = Math.min(min, h);
				max = Math.max(max, h);
			}
			Bridge.LOG.info("[TuKiem] {} buoc {}: {} ms/o, {} us/cot, {} biome, {} mau co do cao {}..{}", c.id, buoc, b / 1_000_000,
				String.format(java.util.Locale.ROOT, "%.1f", b / 4096e3), m.pal().size(), co, min, max);
		}
		var lech = new java.util.ArrayList<Integer>();
		var lechDay = new java.util.ArrayList<Integer>();
		var r = new java.util.Random(3);
		long cot = 0;
		for (int i = 0; i < 200; i++) {
			int x = (r.nextInt(500) - 250) * 16, z = (r.nextInt(500) - 250) * 16;
			long a = System.nanoTime();
			int that = c.caoCot(x, z);
			cot += System.nanoTime() - a;
			if (that == OBanDo.KHONG) continue;
			int uoc = c.caoMau(x, z);
			if (uoc == OBanDo.KHONG) continue;
			lech.add(that - uoc); // có dấu: dương là ước lượng thấp hơn thật
			lechDay.add(Math.abs(uoc - c.sinh.getFirstOccupiedHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
				net.minecraft.world.level.LevelHeightAccessor.create(c.w.getMinY(), c.w.getHeight()), c.rs)));
		}
		java.util.Collections.sort(lech);
		java.util.Collections.sort(lechDay);
		Bridge.LOG.info("[TuKiem] {} do cao chinh xac {} us/cot; mat that tru uoc luong (p5/trung vi/p95) {}, |lech day| (trung vi/p95) {}", c.id, cot / 200_000,
			lech.isEmpty() ? "-" : lech.get(lech.size() * 5 / 100) + "/" + lech.get(lech.size() / 2) + "/" + lech.get(lech.size() * 95 / 100),
			lechDay.isEmpty() ? "-" : lechDay.get(lechDay.size() / 2) + "/" + lechDay.get(lechDay.size() * 95 / 100));
	}

	// ---------- Bản đồ, đột kích ----------
	void khac() {
		kiem("ten va nhom cong trinh", BanDo.ten("minecraft:village_plains").equals("Làng đồng bằng") && BanDo.nhom("minecraft:fortress", "minecraft:the_nether").equals("dia_nguc")
			// cờ boss theo src/congtrinh.json, không đoán theo tên
			&& BanDo.coBoss("minecraft:ancient_city") && BanDo.coBoss("minecraft:monument") && !BanDo.coBoss("minecraft:mansion") && !BanDo.coBoss("minecraft:village_plains"), BanDo.ten("nova_structures:tavern_oak"));
		var d = DotKich.chay(w.getServer(), "trangthai");
		kiem("dot kich tra JSON", d.has("dangCo") || d.has("loi"), d);
		kiem("viec la bi tu choi", !DotKich.chay(w.getServer(), "xoa all").get("ok").getAsBoolean(), "");
	}
}
