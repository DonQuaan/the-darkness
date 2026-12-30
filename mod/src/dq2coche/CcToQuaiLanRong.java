package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/** Tổ quái lan rộng: ô đất lâu không ai ghé thì mọc một tổ đứng yên, đẻ quái mạnh dần; phá tổ được vật liệu vùng. Không sửa khối. Kèm đồ nghề chung của gói. */
public final class CcToQuaiLanRong implements CoChe {
	static final String TO = "dq2.coche.to", CON = "dq2.coche.con";

	@Override
	public void mo(KhungCoChe k) {
		int canh = k.nguyen("o", 128), boLau = k.nguyen("bo_lau", 20), lenCap = k.nguyen("len_cap", 20), capToi = k.nguyen("cap_toi", 3), tongTo = k.nguyen("tong_to", 6);
		int conToi = k.nguyen("con_toi", 4), luaToi = k.nguyen("lua_toi", 24), mauTo = k.nguyen("mau_to", 30), tran = k.nguyen("tran_gio", 3), tro = k.nguyen("tro", 4), vat = k.nguyen("vat", 2);
		int tuoiTo = k.nguyen("tuoi_to", 60), toiDaO = k.nguyen("toi_da_o", 4000);
		demPhut(k);
		k.moiNguoi(100, p -> {
			ServerLevel w = p.level();
			JsonObject da = con(k.soTheGioi(), "o"), to = con(k.soTheGioi(), "to");
			donMoCoi(p, TO, to.keySet());
			if (!noiDat(w)) return;
			String o = khoaO(chieu(w), p.getBlockX(), p.getBlockZ(), canh);
			int cap = da.has(o) ? capTo(phut(k) - da.get(o).getAsLong(), boLau, lenCap, capToi) : 0;
			// đủ số tổ thì tổ già ở nơi không ai đứng nhường chỗ, không thì vài tổ bị bỏ quên khoá cả cơ chế
			String nhuong = cap == 0 || to.size() < tongTo ? null : toBoDi(to, phut(k), tuoiTo, r -> {
				ServerLevel x = the(w.getServer().getAllLevels(), Json2.chu(r, "d", ""));
				return x != null && daNap(x, cho(r));
			});
			if (cap > 0 && (to.size() < tongTo || nhuong != null) && to.entrySet().stream().noneMatch(e -> Json2.chu(e.getValue().getAsJsonObject(), "o", "").equals(o))) {
				int[] lan = k.nho(p, "thu", () -> new int[1]);
				BlockPos cho = choDung(w, p.blockPosition(), 16, 28, p.getRandom());
				Mob m = cho == null ? null : sinh(w, "minecraft:silverfish", cho, TO, 1, 2 + 0.5 * cap);
				if (m == null && ++lan[0] < 12) return; // chưa có chỗ: giữ mốc cũ, nhịp sau thử lại
				lan[0] = 0;
				if (m != null) {
					if (nhuong != null) to.remove(nhuong);
					m.setNoAi(true);
					dat(m, "Tổ quái cấp " + CcKeGietThanhKeThuCo.laMa(cap), mauTo * cap);
					JsonObject r = viTri(new JsonObject(), w, cho);
					r.addProperty("o", o); r.addProperty("cap", cap); r.addProperty("lua", 0); r.addProperty("vung", Vung.cua(w, cho)); r.addProperty("luc", phut(k));
					to.add(m.getStringUUID(), r);
					Chu.chat(p, "Vùng này bỏ lâu nên đã mọc một tổ quái cách bạn " + chiDuong(p, cho) + ". Phá nó lấy vật liệu vùng, để lâu nó đẻ quái mạnh dần.", ChatFormatting.GOLD);
				}
			}
			da.addProperty(o, phut(k));
			gioiHan(da, toiDaO);
			k.ghi();
		});
		k.moiNhip(k.nguyen("de_moi", 30) * 20, s -> {
			JsonObject to = con(k.soTheGioi(), "to");
			for (String id : List.copyOf(to.keySet())) {
				JsonObject r = to.getAsJsonObject(id);
				ServerLevel w = the(s.getAllLevels(), Json2.chu(r, "d", ""));
				if (w == null || !daNap(w, cho(r))) continue;
				Entity goc = w.getEntity(UUID.fromString(id));
				if (goc == null || !goc.isAlive()) { to.remove(id); k.ghi(); continue; }
				int lua = r.get("lua").getAsInt();
				ServerPlayer gan = w.players().stream().filter(p -> !p.isSpectator() && !p.isCreative() && !Guc.dangGuc(p) && p.distanceToSqr(goc) < 576).findFirst().orElse(null);
				if (gan == null || !noiDat(w) || lua >= luaToi || SuatQuai.con(goc.getUUID()) == 0 || w.getEntitiesOfClass(Mob.class, goc.getBoundingBox().inflate(16), m -> m.isAlive() && m.entityTags().contains(CON)).size() >= conToi) continue;
				BlockPos cho = choDung(w, cho(r), 2, 5, w.getRandom());
				if (cho == null) continue;
				if (!de(w, cho, Json2.chu(r, "vung", ""), goc.getUUID(), manh(r.get("cap").getAsInt(), lua), gan)) continue;
				r.addProperty("lua", lua + 1);
				k.ghi();
			}
		});
		k.haQuai((p, e, nguon) -> {
			if (!e.entityTags().contains(TO) || !(con(k.soTheGioi(), "to").remove(e.getStringUUID()) instanceof JsonObject r)) return;
			k.ghi();
			HoSo.congSo(p, k.khoa("pha"), 1);
			int cap = r.get("cap").getAsInt();
			if (k.tranGio(p, "pha", 1, tran) == 0) { Chu.chat(p, "Đã phá tổ. Giờ chơi này bạn nhận đủ " + tran + " lần thưởng tổ rồi.", ChatFormatting.GRAY); return; }
			k.qua(p, "nl:tro_canh", tro * cap);
			k.qua(p, vatLieu(Json2.chu(r, "vung", "")), vat * cap);
		});
		k.trang("minecraft:cobweb", (p, man) -> {
			man.them(Khoi.dong("Vùng không ai ghé quá " + boLau + " phút chơi sẽ mọc tổ. Bạn đã phá " + HoSo.docSo(p, k.khoa("pha")) + " tổ."));
			con(k.soTheGioi(), "to").entrySet().forEach(e -> {
				JsonObject r = e.getValue().getAsJsonObject();
				if (Json2.chu(r, "d", "").equals(chieu(p.level()))) man.them(Khoi.muc("Tổ cấp " + r.get("cap").getAsInt() + " ở " + Vung.ten(Json2.chu(r, "vung", "")) + ", " + chiDuong(p, cho(r))).mon("minecraft:cobweb"));
			});
		}, (p, nut) -> {});
	}

	private static boolean de(ServerLevel w, BlockPos cho, String vung, UUID to, double manh, ServerPlayer gan) {
		List<String> loai = Kho2.tatCa("quai").entrySet().stream().filter(e -> vung.equals(Json2.chu(e.getValue(), "vung", "")) && "thu_dich".equals(Json2.chu(e.getValue(), "loai", ""))).map(Map.Entry::getKey).toList();
		Mob m = loai.isEmpty() ? null : Noi.quai.goi(loai.get(w.getRandom().nextInt(loai.size())), w, Vec3.atBottomCenterOf(cho), to);
		String goc = vung.equals("nether") ? "minecraft:wither_skeleton" : vung.equals("the_end") ? "minecraft:endermite" : w.getRandom().nextBoolean() ? "minecraft:husk" : "minecraft:spider";
		if (m != null) { // loài 2.0 cũng phải mạnh dần như quái gốc
			m.addTag(CON);
			var mau = m.getAttribute(Attributes.MAX_HEALTH);
			mau.setBaseValue(mau.getBaseValue() * manh);
			m.setHealth(m.getMaxHealth());
		} else if ((m = sinh(w, goc, cho, CON, manh, 1)) != null) SuatQuai.nhan(to, m);
		if (m != null) m.setTarget(gan);
		return m != null;
	}

	// ---------- phần thuần ----------
	static String khoaO(String chieu, int x, int z, int canh) { return chieu + "/" + Math.floorDiv(x, canh) + "/" + Math.floorDiv(z, canh); }
	static int capTo(long vang, int boLau, int lenCap, int capToi) { return vang < boLau ? 0 : (int) Math.min(capToi, 1 + (vang - boLau) / Math.max(1, lenCap)); }
	static double manh(int cap, int lua) { return Math.min(2, 1 + 0.2 * (cap - 1) + 0.04 * lua); }
	static String huong(double dx, double dz) { return new String[] {"đông", "đông nam", "nam", "tây nam", "tây", "tây bắc", "bắc", "đông bắc"}[Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]; }
	/** Tổ già nhất đã đủ tuổi và đang ở nơi không ai đứng; null khi không tổ nào nhường chỗ. */
	static String toBoDi(JsonObject to, long nay, int tuoi, java.util.function.Predicate<JsonObject> coNguoi) {
		String ra = null;
		long cu = nay - tuoi;
		for (var e : to.entrySet()) {
			JsonObject r = e.getValue().getAsJsonObject();
			long luc = (long) Json2.so(r, "luc", 0);
			if (luc <= cu && !coNguoi.test(r)) { ra = e.getKey(); cu = luc; }
		}
		return ra;
	}
	/** Giữ sổ mốc ghé không quá toiDa ô: bỏ ô lâu không ghé nhất. */
	static void gioiHan(JsonObject da, int toiDa) {
		while (da.size() > Math.max(0, toiDa)) da.remove(Collections.min(da.entrySet(), Comparator.comparingLong(e -> e.getValue().getAsLong())).getKey());
	}
	static String vatLieu(String vung) {
		return "minecraft:" + switch (vung) {
			case "bai_trieu" -> "prismarine_shard"; case "bien_sau" -> "prismarine_crystals"; case "long_dat" -> "raw_iron"; case "nether" -> "quartz";
			case "nui_bang" -> "packed_ice"; case "rung_dam" -> "slime_ball"; case "sa_mac" -> "gold_nugget"; case "san_chuong" -> "amethyst_shard";
			case "the_end" -> "ender_pearl"; case "bau_troi" -> "feather"; case "co_may" -> "redstone"; case "nghia_dia" -> "bone"; default -> "copper_ingot";
		};
	}

	// ---------- đồ nghề đụng game, dùng chung trong gói ----------
	static void demPhut(KhungCoChe k) { k.moiNhip(1200, s -> { if (!s.getPlayerList().getPlayers().isEmpty()) { k.soTheGioi().addProperty("phut", phut(k) + 1); k.ghi(); } }); }
	static long phut(KhungCoChe k) { return (long) Json2.so(k.soTheGioi(), "phut", 0); }
	static JsonObject con(JsonObject cha, String ten) { if (!cha.has(ten)) cha.add(ten, new JsonObject()); return cha.getAsJsonObject(ten); }
	static String chieu(ServerLevel w) { return w.dimension().identifier().toString(); }
	static ServerLevel the(Iterable<ServerLevel> ds, String chieu) { for (ServerLevel w : ds) if (chieu(w).equals(chieu)) return w; return null; }
	static boolean noiDat(ServerLevel w) { return w.getDifficulty() != Difficulty.PEACEFUL && w.getGameRules().get(GameRules.SPAWN_MOBS) && !chieu(w).equals("thapdem:san"); }
	/** Chỗ này đang chạy và thực thể đã nạp xong; chưa nạp thì không được coi con quái là đã mất. */
	static boolean daNap(ServerLevel w, BlockPos o) { return w.isPositionEntityTicking(o) && w.areEntitiesLoaded(ChunkPos.pack(o)); }
	/** Tên người chơi hay hệ khác đặt; tên loài 2.0 tự mang thì không tính. */
	static boolean coTenRieng(Mob m) { return m.hasCustomName() && Noi.quai.ma(m).isEmpty(); }
	/** Con do cơ chế dựng mà sổ không còn ghi (tổ đã nhường chỗ, dấu bỏ lúc thú ở xa) thì dọn khi có người tới gần. */
	static void donMoCoi(ServerPlayer p, String the, Set<String> conSo) {
		p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m.isAlive() && m.entityTags().contains(the) && !conSo.contains(m.getStringUUID())).forEach(Mob::discard);
	}
	static BlockPos cho(JsonObject r) { return new BlockPos(r.get("x").getAsInt(), r.get("y").getAsInt(), r.get("z").getAsInt()); }
	static JsonObject viTri(JsonObject r, ServerLevel w, BlockPos o) { r.addProperty("d", chieu(w)); r.addProperty("x", o.getX()); r.addProperty("y", o.getY()); r.addProperty("z", o.getZ()); return r; }
	static String chiDuong(ServerPlayer p, BlockPos o) { double dx = o.getX() + 0.5 - p.getX(), dz = o.getZ() + 0.5 - p.getZ(); return Math.round(Math.hypot(dx, dz)) + " khối về hướng " + huong(dx, dz); }
	/** Chỗ đứng được, tối đèn đuốc (không thả quái vào nhà, làng), cách gốc từ tu tới den khối; null khi tám lần thử đều không có. */
	static BlockPos choDung(ServerLevel w, BlockPos goc, int tu, int den, RandomSource r) {
		for (int i = 0; i < 8; i++) {
			double a = r.nextDouble() * Math.PI * 2, xa = tu + r.nextDouble() * (den - tu);
			BlockPos cot = goc.offset((int) Math.round(Math.cos(a) * xa), 0, (int) Math.round(Math.sin(a) * xa));
			for (int dy = 6; dy >= -8 && w.isLoaded(cot); dy--) {
				BlockPos o = cot.above(dy);
				if (w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, o) == 0 && w.getBlockState(o.below()).isFaceSturdy(w, o.below(), Direction.UP) && w.getFluidState(o).isEmpty() && w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(o.getX() + 0.5, o.getY(), o.getZ() + 0.5))) return o;
			}
		}
		return null;
	}
	/** Dựng một quái gốc tại chỗ, gắn thẻ, nhân máu, phóng to co lần (chật thì để cỡ thường); null khi mã không phải quái, chỗ không đứng vừa hoặc thế giới từ chối. */
	static Mob sinh(ServerLevel w, String loai, BlockPos o, String the, double heMau, double co) {
		if (!(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(loai)).create(w, EntitySpawnReason.EVENT) instanceof Mob m)) return null;
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, w.getRandom().nextFloat() * 360, 0);
		m.finalizeSpawn(w, w.getCurrentDifficultyAt(o), EntitySpawnReason.EVENT, null);
		m.stopRiding(); m.ejectPassengers(); // không kèm kỵ sĩ hay thú cưỡi
		if (co > 1) m.setBaby(false);
		var coTo = m.getAttribute(Attributes.SCALE);
		coTo.setBaseValue(co); m.refreshDimensions();
		if (!w.noCollision(m)) { // to quá thì kẹt tường và tự ngạt chết
			coTo.setBaseValue(1); m.refreshDimensions();
			if (!w.noCollision(m)) return null;
		}
		m.addTag(the);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(m.getAttributeBaseValue(Attributes.MAX_HEALTH) * heMau);
		m.setHealth(m.getMaxHealth());
		return w.addFreshEntity(m) ? m : null;
	}
	/**
	 * Husk, zombie ngập nước lâu thì game thay bằng con mới, chép thẻ và tên nhưng trả máu tối đa, sức đánh, cỡ về như con thường: mang sang cho đủ.
	 * Gọi ngay trong MOB_CONVERSION được: Runeforged chép cấp và phần máu còn lại sang con mới trước khi thả, nên không coi nó là quái mới mà đổ đầy máu.
	 */
	static void giuSuc(Mob cu, Mob moi) {
		for (var x : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.SCALE)) if (cu.getAttribute(x) != null && moi.getAttribute(x) != null) moi.getAttribute(x).setBaseValue(cu.getAttributeBaseValue(x));
		moi.setGlowingTag(cu.hasGlowingTag());
		moi.setHealth(cu.getHealth());
	}
	/** Biến thành con có tên: ở lại, phát sáng, máu mau. */
	static void dat(Mob m, String ten, double mau) {
		m.setPersistenceRequired(); m.setGlowingTag(true); m.setCustomName(Component.literal(ten)); m.setCustomNameVisible(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau); m.setHealth(m.getMaxHealth());
	}
}
