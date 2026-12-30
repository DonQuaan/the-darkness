package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** La bàn linh cảm: cầm trên tay thì nghe nhịp, càng gần rương chưa mở hay tổ quái nhịp càng dồn. Không nói hướng, không nói toạ độ. */
public final class CcLaBanLinhCam implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int bk = Math.max(4, Math.min(16, k.nguyen("ban_kinh", 16))), nhanh = k.nguyen("nhip_nhanh", 10), cham = k.nguyen("nhip_cham", 50), gia = k.nguyen("thach_anh", 4);
		k.moiNguoi(10, p -> {
			if (!dangCam(p)) return;
			double d = gan(k, p, bk);
			int[] s = k.nho(p, "nhip", () -> new int[1]);
			if (d > bk) {
				s[0] = 0;
				return;
			}
			if (s[0] == 0) k.nhanh(p, "La bàn rung: quanh đây có gì đó. Nhịp càng dồn là càng gần.", ChatFormatting.AQUA);
			if (Nhip2.tick() - s[0] < LuatLaBan.khoang(d, bk, nhanh, cham)) return;
			s[0] = Nhip2.tick();
			p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_BASEDRUM, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.7f, (float) (1.6 - 0.8 * d / bk), p.getRandom().nextLong()));
		});
		k.dungMon((p, tay, mon) -> {
			ItemStack phu = p.getOffhandItem();
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !mon.is(Items.COMPASS) || !phu.is(Items.AMETHYST_SHARD) || !mon.getComponentsPatch().isEmpty()) return InteractionResult.PASS;
			if (phu.getCount() < gia) Chu.nhanh(p, "Cần " + gia + " mảnh thạch anh tím ở tay phụ.", ChatFormatting.YELLOW);
			else che(k, p, mon, phu, gia);
			return InteractionResult.SUCCESS;
		});
		k.dungKhoi((p, tay, o) -> {
			BlockPos cho = o.getBlockPos().immutable();
			boolean cam = dangCam(p); // la bàn được người khác tặng cũng tính
			if (tay != InteractionHand.MAIN_HAND || !cam && HoSo.docSo(p, k.khoa("dung")) == 0 || !(p.level().getBlockEntity(cho) instanceof RandomizableContainer r) || r.getLootTable() == null) return InteractionResult.PASS;
			String dau = dau(p.level(), cho);
			// chỉ tính khi rương thật sự mở ra được
			k.sau(1, () -> {
				String cu = HoSo.docChu(p, k.khoa("mo"));
				if (p.isRemoved() || p.containerMenu == p.inventoryMenu || LuatLaBan.co(cu, dau)) return;
				HoSo.ghiChu(p, k.khoa("mo"), LuatLaBan.them(cu, dau, 150));
				if (cam && k.tranGio(p, "ruong", 1, k.nguyen("tran_gio", 6)) > 0) k.qua(p, "nl:dong_an", 1);
			});
			return InteractionResult.PASS;
		});
		k.trang("minecraft:compass", (p, man) -> man.them(Khoi.dong("Chế: la bàn thường ở tay chính, " + gia + " mảnh thạch anh tím ở tay phụ, cúi rồi bấm chuột phải."))
			.them(Khoi.muc("Cầm La bàn linh cảm thì nghe nhịp khi trong " + bk + " khối có rương chưa mở, lồng sinh quái hay một bầy quái lạ."))
			.them(Khoi.muc("Mở được rương khi đang cầm la bàn thì nhặt thêm Đồng Ấn Cũ, tối đa " + k.nguyen("tran_gio", 6) + " lần mỗi giờ chơi.")), (p, nut) -> {});
	}

	private static void che(KhungCoChe k, ServerPlayer p, ItemStack thuong, ItemStack thachAnh, int gia) {
		thachAnh.shrink(gia);
		thuong.shrink(1);
		ItemStack la = new ItemStack(Items.COMPASS);
		CompoundTag t = new CompoundTag();
		t.putBoolean("cc122", true);
		la.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		la.set(DataComponents.CUSTOM_NAME, Chu.hien("La bàn linh cảm", ChatFormatting.AQUA));
		if (!p.getInventory().add(la)) p.spawnAtLocation(p.level(), la);
		HoSo.ghiSo(p, k.khoa("dung"), 1);
		Chu.chat(p, "Đã chế La bàn linh cảm. Cầm nó trên tay rồi nghe nhịp.", ChatFormatting.AQUA);
	}

	private static boolean dangCam(ServerPlayer p) {
		return laBan(p.getMainHandItem()) || laBan(p.getOffhandItem());
	}

	private static boolean laBan(ItemStack s) {
		return s.is(Items.COMPASS) && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr("cc122", false);
	}

	/** Khoảng cách tới dấu vết gần nhất trong bk khối; rất lớn khi không có. Chỉ nhìn vật chứa trong các chunk đã nạp. */
	private static double gan(KhungCoChe k, ServerPlayer p, int bk) {
		ServerLevel w = p.level();
		BlockPos o = p.blockPosition();
		String daMo = HoSo.docChu(p, k.khoa("mo"));
		double gan = Double.MAX_VALUE;
		for (int cx = o.getX() - bk >> 4; cx <= o.getX() + bk >> 4; cx++) for (int cz = o.getZ() - bk >> 4; cz <= o.getZ() + bk >> 4; cz++) {
			LevelChunk c = w.getChunkSource().getChunkNow(cx, cz);
			if (c == null) continue;
			for (Map.Entry<BlockPos, BlockEntity> e : c.getBlockEntities().entrySet()) {
				double d = Math.sqrt(e.getKey().distSqr(o));
				BlockEntity b = e.getValue();
				boolean dauVet = b instanceof SpawnerBlockEntity || b instanceof TrialSpawnerBlockEntity || b instanceof RandomizableContainerBlockEntity r && !(b instanceof DispenserBlockEntity) && r.getLootTable() != null && !LuatLaBan.co(daMo, dau(w, e.getKey()));
				if (dauVet && d <= bk) gan = Math.min(gan, d);
			}
		}
		List<Mob> bay = w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(bk), m -> m.isAlive() && LuatLaBan.quaiDu(Noi.quai.ma(m)));
		if (bay.size() >= k.nguyen("to_quai", 3)) for (Mob m : bay) gan = Math.min(gan, m.distanceTo(p));
		return gan;
	}

	private static String dau(ServerLevel w, BlockPos o) {
		return w.dimension().identifier().getPath() + "/" + o.asLong();
	}
}

/** Phần tính của la bàn linh cảm, thử được ngoài game. */
final class LuatLaBan {
	/** Số tick giữa hai nhịp: sát bên thì nhanh, ở mép tầm thì cham. */
	static int khoang(double d, int bk, int nhanh, int cham) {
		return (int) Math.round(nhanh + (cham - nhanh) * Math.max(0, Math.min(1, d / bk)));
	}

	/** Chỉ loài 2.0 đánh người mới làm la bàn rung; thú hiền và trung lập thì không. */
	static boolean quaiDu(String maQuai) {
		String loai = Json2.chu(Kho2.tatCa("quai").getOrDefault(maQuai, new JsonObject()), "loai", "");
		return loai.equals("thu_dich") || loai.equals("tinh_anh");
	}

	static boolean co(String ds, String dau) {
		return ("," + ds + ",").contains("," + dau + ",");
	}

	/** Thêm vào cuối danh sách, quá toiDa thì bỏ mục cũ nhất. */
	static String them(String ds, String dau, int toiDa) {
		String moi = ds.isEmpty() ? dau : ds + "," + dau;
		String[] a = moi.split(",");
		return a.length <= toiDa ? moi : String.join(",", List.of(a).subList(a.length - toiDa, a.length));
	}
}
