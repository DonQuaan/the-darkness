package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Vết tích sau trận: nơi hạ boss mọc đài đá tạm và còn quái tàn dư vài ngày có người chơi, ai tới sau cũng dọn được. Sổ thế giới: ngay, id, ds. */
public final class CcVetTichSauTran implements CoChe {
	private KhungCoChe k;

	static boolean hetHan(long ngay, long tao, int song) { return ngay - tao >= song; }
	/** Số con cần thả thêm: không quá số còn phải hạ trừ con đang đứng đó, không quá một đợt. */
	static int canTha(int con, int dangSong, int moiDot) { return Math.max(0, Math.min(con - dangSong, moiDot)); }
	/** Vết tích cùng chiều gần (x, z) nhất trong bán kính r, hoặc null. */
	static JsonObject gan(JsonArray ds, String chieu, int x, int z, double r) {
		return cac(ds).filter(v -> v.get("chieu").getAsString().equals(chieu) && Math.hypot(so(v, "x") - x, so(v, "z") - z) <= r)
			.min(Comparator.comparingDouble(v -> Math.hypot(so(v, "x") - x, so(v, "z") - z))).orElse(null);
	}

	static JsonObject vetMoi(int id, String chieu, int x, int y, int z) { return new Gson().toJsonTree(Map.of("id", id, "chieu", chieu, "x", x, "y", y, "z", z, "ai", List.of())).getAsJsonObject(); }

	/** Nơi boss ngã. */
	record Cho(ServerLevel w, BlockPos o) {}

	/** Nơi boss vừa ngã, gọi trong móc bossHa. Khung không báo chỗ thì lấy chỗ người còn đang đánh; mọi người đã rời trận thì null. */
	static Cho choHa(List<ServerPlayer> ds) {
		var ha = dqchung.SuKien.noiHa();
		if (ha != null) return new Cho(ha.w(), BlockPos.containing(ha.cho()));
		int i = conDanh(ds.stream().mapToInt(Nhip2::tuGiaoChien).toArray(), 200);
		return i < 0 ? null : new Cho(ds.get(i).level(), ds.get(i).blockPosition());
	}

	/** Người giao chiến gần đây nhất và chưa quá han tick; -1 khi không ai. */
	static int conDanh(int[] tu, int han) {
		int ra = -1;
		for (int i = 0; i < tu.length; i++) if (tu[i] < han && (ra < 0 || tu[i] < tu[ra])) ra = i;
		return ra;
	}

	/** Boss ngã giữa trời thì đài mọc ở mặt đất ngay dưới, tối đa 24 khối; dưới đó là vực thì giữ nguyên chỗ. */
	private static BlockPos matDat(ServerLevel w, BlockPos o) {
		for (int i = 0; i <= 24 && w.isLoaded(o); i++) if (!w.getBlockState(o.below(i + 1)).canBeReplaced() || !w.getFluidState(o.below(i)).isEmpty()) return o.below(i);
		return o;
	}

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		int song = k.nguyen("song_ngay", 3);
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			List<ServerPlayer> ds = duCong.stream().map(s.getPlayerList()::getPlayer).filter(Objects::nonNull).toList();
			Cho cho = trongRaid || ds.isEmpty() ? null : choHa(ds);
			if (cho != null) dung(ds, cho, ma);
		});
		k.moiNguoi(60, this::canhO);
		k.haQuai((p, e, nguon) -> cac(ds()).filter(v -> e.entityTags().contains(the(v))).findFirst().ifPresent(v -> ha(p, v)));
		// đánh mà không ra đòn cuối vẫn là góp tay
		k.danhTrung((p, e, nguon, st) -> cac(ds()).filter(v -> e.entityTags().contains(the(v))).findFirst().ifPresent(v -> gopTay(p, v)));
		k.ngayMoi((s, n) -> {
			if (s.getPlayerList().getPlayers().isEmpty()) return; // chỉ đếm ngày có người chơi
			int ngay = so(k.soTheGioi(), "ngay") + 1;
			k.soTheGioi().addProperty("ngay", ngay);
			cac(ds()).filter(v -> hetHan(ngay, so(v, "tao"), song)).toList().forEach(this::bo);
			k.ghi();
		});
		k.trang("minecraft:chiseled_stone_bricks", (p, man) -> {
			man.them(Khoi.dong("Nơi boss ngã xuống còn đài đá và quái tàn dư. Tới dọn hết để lấy Tro canh, " + song + " ngày là tan."));
			if (ds().isEmpty()) man.them(Khoi.dong("Chưa có vết tích nào."));
			cac(ds()).forEach(v -> man.them(Khoi.muc("Tàn dư của " + boss(v) + ": " + toaDo(v) + " (" + tenChieu(v) + "), còn " + so(v, "con") + " con, " + (song - so(k.soTheGioi(), "ngay") + so(v, "tao")) + " ngày").mon("minecraft:soul_lantern")));
		}, (p, nut) -> {});
	}

	private void dung(List<ServerPlayer> ai, Cho cho, String ma) {
		String chieu = cho.w().dimension().identifier().toString();
		if (chieu.equals("thapdem:san")) return;
		BlockPos o = matDat(cho.w(), cho.o());
		JsonObject v = gan(ds(), chieu, o.getX(), o.getZ(), 32), so = k.soTheGioi();
		if (v == null) {
			if (ds().size() >= 12) bo(ds().get(0).getAsJsonObject());
			so.addProperty("id", so(so, "id") + 1);
			v = vetMoi(so(so, "id"), chieu, o.getX(), o.getY(), o.getZ());
			ds().add(v);
		}
		v.addProperty("boss", ma);
		v.addProperty("tao", so(so, "ngay"));
		v.addProperty("con", k.nguyen("so_quai", 8));
		k.ghi();
		for (ServerPlayer q : ai) Chu.chat(q, "Trận đánh để lại vết tích ở " + toaDo(v) + " (" + tenChieu(v) + "). Quái tàn dư còn ở đó, tới dọn trước khi nó tan.", ChatFormatting.GOLD);
	}

	/** Người ở gần thì dựng lại đài, rắc hạt và thả tàn dư. */
	private void canhO(ServerPlayer p) {
		ServerLevel w = (ServerLevel) p.level();
		JsonObject v = gan(ds(), w.dimension().identifier().toString(), p.getBlockX(), p.getBlockZ(), 40);
		if (v == null || Math.abs(p.getBlockY() - so(v, "y")) > 16) return;
		BlockPos goc = new BlockPos(so(v, "x"), so(v, "y"), so(v, "z"));
		KhoiTam.go(chu(v)); // gỡ rồi đặt lại trong cùng tick nên đài không nhấp nháy
		if (w.players().stream().noneMatch(q -> q.getBoundingBox().intersects(new AABB(goc).expandTowards(0, 2, 0)))) // không xây đè lên người
			for (int i = 0; i < 3; i++) KhoiTam.dat(w, goc.above(i), (i < 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.SOUL_LANTERN).defaultBlockState(), 200, chu(v));
		w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, goc.getX() + 0.5, goc.getY() + 3.3, goc.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
		if (p.blockPosition().distSqr(goc) > 576 || !k.hoi(p, "tha" + so(v, "id"), 600)) return;
		if (w.getDifficulty() == Difficulty.PEACEFUL) {
			k.nhanh(p, "Độ khó Yên bình nên tàn dư chưa ra", ChatFormatting.GRAY);
			return;
		}
		int dang = w.getEntitiesOfClass(Mob.class, new AABB(goc).inflate(16), m -> m.isAlive() && m.entityTags().contains(the(v))).size();
		int choTrong = Math.max(0, k.nguyen("so_quai", 8) - SuatQuai.dangSong(chu(v))); // con chạy xa vẫn tính, không dồn đàn
		int can = Math.min(Math.min(canTha(so(v, "con"), dang, k.nguyen("moi_dot", 3)), choTrong), SuatQuai.con(chu(v)));
		for (int lan = 0; lan < 24 && can > 0; lan++) {
			BlockPos o = goc.offset(w.getRandom().nextInt(13) - 6, w.getRandom().nextInt(5) - 2, w.getRandom().nextInt(13) - 6);
			if (!w.isLoaded(o)) continue;
			boolean ngap = w.getBlockState(o).is(Blocks.WATER) && w.getBlockState(o.above()).is(Blocks.WATER); // boss ngã dưới nước thì tàn dư là xác chết đuối
			boolean kho = w.getBlockState(o).isAir() && w.getBlockState(o.above()).isAir() && w.getBlockState(o.below()).isFaceSturdy(w, o.below(), Direction.UP);
			Mob m = ngap ? EntityTypes.DROWNED.spawn(w, o, EntitySpawnReason.EVENT) : kho ? EntityTypes.HUSK.spawn(w, o, EntitySpawnReason.EVENT) : null;
			if (m == null) continue;
			m.addTag(the(v));
			m.setCustomName(Chu.hien("Tàn dư trận đấu", ChatFormatting.GRAY));
			SuatQuai.nhan(chu(v), m);
			can--;
		}
		k.nhanh(p, "Tàn dư của " + boss(v) + " còn " + so(v, "con") + " con, dọn hết để nhận quà", ChatFormatting.GOLD);
	}

	/** Một con tàn dư bị hạ; con cuối thì chia quà cho mọi người đã góp tay, ai vắng thì quà được giữ. */
	private void ha(ServerPlayer p, JsonObject v) {
		gopTay(p, v);
		JsonArray ai = v.getAsJsonArray("ai");
		v.addProperty("con", so(v, "con") - 1);
		k.ghi();
		if (so(v, "con") > 0) {
			k.nhanh(p, "Tàn dư còn " + so(v, "con") + " con", ChatFormatting.GRAY);
			return;
		}
		bo(v);
		var s = p.level().getServer();
		for (JsonElement x : ai) {
			UUID u = UUID.fromString(x.getAsString());
			ServerPlayer q = s.getPlayerList().getPlayer(u);
			if (q == null || k.tranGio(q, "thuong", 1, k.nguyen("tran_gio", 2)) > 0) Qua2.trao(s, u, "nl:tro_canh", 1, k.nguyen("tro", 6), k.ten());
			else Chu.chat(q, "Giờ chơi này bạn đã nhận đủ quà dọn vết tích.", ChatFormatting.GRAY);
		}
		for (ServerPlayer q : s.getPlayerList().getPlayers()) Chu.chat(q, "Vết tích của " + boss(v) + " đã được dọn sạch.", ChatFormatting.GOLD);
	}

	private void gopTay(ServerPlayer p, JsonObject v) {
		JsonArray ai = v.getAsJsonArray("ai");
		if (ai.contains(new JsonPrimitive(p.getUUID().toString()))) return;
		ai.add(p.getUUID().toString());
		k.ghi();
	}

	private JsonArray ds() {
		if (!k.soTheGioi().has("ds")) k.soTheGioi().add("ds", new JsonArray());
		return k.soTheGioi().getAsJsonArray("ds");
	}

	private void bo(JsonObject v) { KhoiTam.go(chu(v)); ds().remove(v); }
	private static java.util.stream.Stream<JsonObject> cac(JsonArray ds) { return ds.asList().stream().map(JsonElement::getAsJsonObject); }
	private static int so(JsonObject o, String ten) { return o.has(ten) ? o.get(ten).getAsInt() : 0; }
	private static String the(JsonObject v) { return "dq2.vt." + so(v, "id"); }
	private static UUID chu(JsonObject v) { return new UUID(0x6363313039L, so(v, "id")); } // chủ của khối tạm và suất quái
	private static String toaDo(JsonObject v) { return "x " + so(v, "x") + ", y " + so(v, "y") + ", z " + so(v, "z"); }
	private static String tenChieu(JsonObject v) { String c = v.get("chieu").getAsString(); return c.endsWith("overworld") ? "mặt đất" : c.endsWith("the_nether") ? "Hoả Ngục" : c.endsWith("the_end") ? "Hư Vô" : c.equals("thapdem:mien") ? "Miền Thắp Đêm" : "chiều khác"; }
	private static String boss(JsonObject v) { var o = Kho2.mot("boss", v.get("boss").getAsString()); return o != null && o.has("ten") ? o.get("ten").getAsString() : "một con trùm"; }
}
