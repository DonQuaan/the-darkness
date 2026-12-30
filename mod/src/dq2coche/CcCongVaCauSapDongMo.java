package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/** Cổng và cầu sập: khoanh một khoảng trống, bấm nút đã gắn thì khối trượt vào hay rút ra, rung chuông báo động thì đóng. Khối là khối tạm của KhoiTam. */
public final class CcCongVaCauSapDongMo implements CoChe {
	static final int BUOC = 16, LAU = 1 << 30;
	private final Set<UUID> daDong = new HashSet<>(), chay = new HashSet<>();
	private final Set<Entity> hinh = new HashSet<>();

	@Override
	public void mo(KhungCoChe k) {
		int oToiDa = k.nguyen("o_toi_da", 30), moiNguoi = k.nguyen("cong_moi_nguoi", 3), tong = k.nguyen("cong_toi_da", 8);
		k.dungKhoi((p, tay, hit) -> {
			Block khoi = p.level().getBlockState(hit.getBlockPos()).getBlock();
			if (tay != InteractionHand.MAIN_HAND || p.isSecondaryUseActive() || Guc.dangGuc(p) || !laNut(khoi)) return InteractionResult.PASS;
			for (var e : cong(k).entrySet()) {
				JsonObject c = e.getValue().getAsJsonObject();
				if (dungChieu(p, c) && coNut(c.getAsJsonArray("bam"), hit.getBlockPos().asLong())) doi(k, p, e.getKey(), c, khoi instanceof BellBlock || !dangDong(p.level(), c));
			}
			return InteractionResult.PASS;
		});
		Nhip2.moi(100, s -> { if (!k.bat() && !daDong.isEmpty()) { daDong.forEach(KhoiTam::go); daDong.clear(); } });
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> hinh.forEach(Entity::discard));
		k.dongServer(() -> { daDong.clear(); chay.clear(); hinh.clear(); });
		k.trang("minecraft:iron_bars", (p, man) -> {
			long[] g = nhap(k, p);
			man.them(Khoi.dong("Nhìn vào mặt khối sát khoảng trống rồi lấy hai góc đối nhau. Cao từ hai khối là cổng hạ từ trên xuống, phẳng một lớp là cầu."));
			man.them(Khoi.the("Góc một: " + (g[0] == Long.MIN_VALUE ? "chưa có" : BlockPos.of(g[0]).toShortString()) + ", góc hai: " + (g[1] == Long.MIN_VALUE ? "chưa có" : BlockPos.of(g[1]).toShortString()))
				.nut("goc:0", "Lấy góc một").nut("goc:1", "Lấy góc hai").nut("lap", "Lập cổng"));
			for (var e : cong(k).entrySet()) {
				JsonObject c = e.getValue().getAsJsonObject();
				if (!cuaToi(p, c)) continue;
				BlockPos a = goc(c, "a"), b = goc(c, "b");
				man.them(Khoi.muc("Cổng " + a.toShortString() + ", " + soO(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ()) + " ô, " + c.getAsJsonArray("bam").size() + " nút hay chuông")
					.mon("minecraft:iron_bars").nut("doi:" + e.getKey(), "Đóng hoặc mở").nut("gan:" + e.getKey(), "Gắn nút, chuông đang nhìn").nut("bo:" + e.getKey(), "Bỏ cổng"));
			}
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) return; // gói nút từ máy người chơi không qua cửa lệnh nên phải tự hỏi
			long[] g = nhap(k, p);
			JsonObject ds = cong(k);
			ServerLevel w = p.level();
			BlockHitResult tia = p.pick(8, 1, false) instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h : null;
			BlockPos nhin = tia == null ? null : tia.getBlockPos();
			String id = nut.substring(nut.indexOf(':') + 1);
			if (nut.startsWith("goc:")) {
				if (nhin == null) Chu.chat(p, "Nhìn thẳng vào một khối trong tầm 8 khối rồi lấy góc.", ChatFormatting.YELLOW);
				else g[id.equals("1") ? 1 : 0] = nhin.relative(tia.getDirection()).asLong();
			} else if (nut.equals("lap") && (g[0] == Long.MIN_VALUE || g[1] == Long.MIN_VALUE)) Chu.chat(p, "Lấy đủ hai góc rồi mới lập cổng.", ChatFormatting.YELLOW);
			else if (nut.equals("lap")) {
				BlockPos a = BlockPos.of(g[0]), b = BlockPos.of(g[1]);
				long cua = ds.entrySet().stream().filter(e -> cuaToi(p, e.getValue().getAsJsonObject())).count();
				boolean chong = ds.entrySet().stream().map(e -> e.getValue().getAsJsonObject()).anyMatch(c -> dungChieu(p, c) && hop(a, b).intersects(hop(goc(c, "a"), goc(c, "b"))));
				if (cua >= moiNguoi || ds.size() >= tong || chong || !hopLe(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ(), oToiDa) || p.blockPosition().distSqr(a) > 576 || !p.mayBuild() || !w.mayInteract(p, a) || !w.mayInteract(p, b)
					|| BlockPos.betweenClosedStream(a, b).anyMatch(o -> !w.getBlockState(o).canBeReplaced()))
					Chu.chat(p, "Chưa lập được: đứng gần đó, khoảng phải trống, tối đa " + oToiDa + " ô, không đè cổng khác. Mỗi người giữ " + moiNguoi + " cổng, cả máy chủ " + tong + ".", ChatFormatting.YELLOW);
				else {
					JsonObject c = new JsonObject();
					c.addProperty("chu", p.getStringUUID());
					c.addProperty("chieu", w.dimension().identifier().toString());
					c.addProperty("a", a.asLong());
					c.addProperty("b", b.asLong());
					c.add("bam", new JsonArray());
					ds.add("c" + Long.toHexString(w.getGameTime()) + "." + ds.size(), c);
				}
			} else if (ds.get(id) instanceof JsonObject c && cuaToi(p, c)) {
				BlockPos a = goc(c, "a");
				if (!dungChieu(p, c) || p.blockPosition().distSqr(a) > 576) Chu.chat(p, "Lại gần cổng đó đã.", ChatFormatting.YELLOW);
				else if (nut.startsWith("doi:")) doi(k, p, id, c, !dangDong(w, c));
				else if (nut.startsWith("bo:")) { KhoiTam.go(ma(id)); ds.remove(id); }
				else if (nut.startsWith("gan:") && nhin != null && c.getAsJsonArray("bam").size() < 4 && nhin.distSqr(a) <= 256 && laNut(w.getBlockState(nhin).getBlock())) {
					if (coNut(c.getAsJsonArray("bam"), nhin.asLong())) Chu.chat(p, "Nút hay chuông này đã gắn vào cổng rồi.", ChatFormatting.YELLOW);
					else c.getAsJsonArray("bam").add(nhin.asLong());
				}
				else Chu.chat(p, "Nhìn thẳng vào một nút hay chuông cách cổng không quá 16 khối, mỗi cổng gắn được 4 cái.", ChatFormatting.YELLOW);
			}
			k.ghi();
			k.moTrang(p);
		});
	}

	private void doi(KhungCoChe k, ServerPlayer p, String id, JsonObject c, boolean dong) {
		ServerLevel w = p.level();
		UUID cua = ma(id);
		BlockPos a = goc(c, "a"), b = goc(c, "b");
		if (dong == dangDong(w, c) || chay.contains(cua)) return;
		int rx = Math.abs(b.getX() - a.getX()) + 1, ry = Math.abs(b.getY() - a.getY()) + 1, rz = Math.abs(b.getZ() - a.getZ()) + 1, truc = truc(rx, ry, rz), dai = truc == 0 ? rx : truc == 1 ? ry : rz;
		// mở cổng thì không ai bị kẹp: người đang đào dở trong khung vẫn phải được thả ra
		if ((dong || truc != 1) && !w.getEntitiesOfClass(LivingEntity.class, hop(a, b).expandTowards(0, 1, 0)).isEmpty()) { k.nhanh(p, "Có người hoặc thú đang ở chỗ cổng, cơ cấu đứng yên.", ChatFormatting.YELLOW); return; }
		if (!k.hoi(p, "doi." + id, 40)) return;
		if (!dong) KhoiTam.go(cua);
		var khoi = Blocks.REINFORCED_DEEPSLATE.defaultBlockState(); // pít tông không đẩy được, đào không rơi gì: không nhân bản được
		CompoundTag t = new CompoundTag();
		t.put("block_state", net.minecraft.world.level.block.state.BlockState.CODEC.encodeStart(NbtOps.INSTANCE, khoi).getOrThrow());
		t.putInt("teleport_duration", 2);
		Map<Entity, BlockPos> ds = new LinkedHashMap<>();
		for (BlockPos o : BlockPos.betweenClosed(a, b)) {
			Entity e = EntityType.loadEntityRecursive(EntityTypes.BLOCK_DISPLAY, t, w, EntitySpawnReason.COMMAND, x -> x);
			if (e == null) continue;
			truot(e, o, truc, lech(dai, 0, BUOC, dong));
			if (w.addFreshEntity(e)) ds.put(e, o.immutable());
		}
		hinh.addAll(ds.keySet());
		chay.add(cua);
		w.playSound(null, a, dong ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.2f, 0.6f);
		Nhip2.lap(1, BUOC + 2, i -> {
			if (i <= BUOC && k.bat()) { ds.forEach((e, o) -> truot(e, o, truc, lech(dai, i, BUOC, dong))); return true; }
			ds.keySet().forEach(Entity::discard);
			hinh.removeAll(ds.keySet());
			chay.remove(cua);
			if (!dong || !k.bat() || !cong(k).has(id)) return false; // cổng vừa bị bỏ lúc đang trượt: đặt khối xuống thì không còn nút nào mở được
			if (w.getEntitiesOfClass(LivingEntity.class, hop(a, b)).isEmpty() && BlockPos.betweenClosedStream(a, b).allMatch(o -> KhoiTam.dat(w, o, khoi, LAU, cua, true))) daDong.add(cua);
			else { KhoiTam.go(cua); k.nhanh(p, "Cổng kẹt, chưa đóng được. Dọn chỗ rồi thử lại.", ChatFormatting.YELLOW); }
			return false;
		});
	}

	private static void truot(Entity e, BlockPos o, int truc, double d) { e.setPos(o.getX() + (truc == 0 ? d : 0), o.getY() + (truc == 1 ? d : 0), o.getZ() + (truc == 2 ? d : 0)); }
	private static long[] nhap(KhungCoChe k, ServerPlayer p) { return k.nho(p, "goc", () -> new long[] {Long.MIN_VALUE, Long.MIN_VALUE}); }
	private static boolean laNut(Block b) { return b instanceof ButtonBlock || b instanceof BellBlock; }
	private static boolean cuaToi(ServerPlayer p, JsonObject c) { return c.get("chu").getAsString().equals(p.getStringUUID()); }
	private static boolean dungChieu(ServerPlayer p, JsonObject c) { return c.get("chieu").getAsString().equals(p.level().dimension().identifier().toString()); }
	private static BlockPos goc(JsonObject c, String ten) { return BlockPos.of(c.get(ten).getAsLong()); }
	/** Còn ô nào của khung mang khối tạm là đang đóng: ai đào thủng vài ô thì lần bấm sau vẫn mở cả cổng. */
	private static boolean dangDong(ServerLevel w, JsonObject c) { return BlockPos.betweenClosedStream(goc(c, "a"), goc(c, "b")).anyMatch(o -> KhoiTam.la(w, o)); }
	private static AABB hop(BlockPos a, BlockPos b) { return AABB.encapsulatingFullBlocks(a, b); }
	private static UUID ma(String id) { return UUID.nameUUIDFromBytes(("cong|" + id).getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
	private static JsonObject cong(KhungCoChe k) { if (!k.soTheGioi().has("cong")) k.soTheGioi().add("cong", new JsonObject()); return k.soTheGioi().getAsJsonObject("cong"); }

	/** So bằng số nguyên: gson so số đọc từ đĩa qua double nên ở xa gốc toạ độ sẽ nhận nhầm khối kề. */
	static boolean coNut(JsonArray bam, long o) {
		for (JsonElement x : bam) if (x.getAsLong() == o) return true;
		return false;
	}

	/** Số ô của hộp khoanh bởi hai góc lệch nhau dx, dy, dz. */
	static long soO(int dx, int dy, int dz) { return (Math.abs(dx) + 1L) * (Math.abs(dy) + 1) * (Math.abs(dz) + 1); }
	static boolean hopLe(int dx, int dy, int dz, int toiDa) { return Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) < 16 && soO(dx, dy, dz) <= toiDa; }
	/** Trục trượt: 1 là hạ từ trên xuống (cổng), 0 hay 2 là trượt ngang theo cạnh dài (cầu). */
	static int truc(int rx, int ry, int rz) { return ry > 1 ? 1 : rx >= rz ? 0 : 2; }
	/** Đoạn còn lệch ở bước i: đóng thì từ cả chiều dài về 0, mở thì ngược lại. */
	static double lech(int dai, int i, int buoc, boolean dong) { double t = Math.min(1, (double) i / buoc); return dai * (dong ? 1 - t : t); }
}
