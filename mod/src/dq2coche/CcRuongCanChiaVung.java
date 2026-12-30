package dq2coche;

import dq2coche.CcPhongBayVaCoQuan.CongTrinhDang;
import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Rương cần chìa vùng: rương loot lớn trong công trình bị khoá, chỉ mở bằng chìa của đúng vùng, rơi khi hạ tinh nhuệ. */
public final class CcRuongCanChiaVung implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int mau = k.nguyen("mau", 40), chac = k.nguyen("chac", 12), giu = k.nguyen("giu", 3), tran = k.nguyen("tran", 6);
		double ti = k.so("ti", 0.08);
		k.haQuai((p, e, nguon) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e) || Guc.dangGuc(p)) return;
			String vung = vung((ServerLevel) e.level(), e.blockPosition()), khoa = k.khoa(vung);
			long co = HoSo.docSo(p, khoa);
			if (co >= giu) return;
			boolean tinh = e.getMaxHealth() >= mau || e.entityTags().stream().anyMatch(t -> t.equals("dqquai.hang.tinhnhue") || t.equals("dqquai.hang.hungthan"));
			long truot = HoSo.docSo(p, k.khoa("truot"));
			if (!rot(tinh, p.getRandom().nextDouble(), ti, truot, chac)) {
				HoSo.ghiSo(p, k.khoa("truot"), truot + 1);
				return;
			}
			if (k.tranGio(p, "chia", 1, tran) == 0) return;
			HoSo.ghiSo(p, k.khoa("truot"), 0);
			HoSo.ghiSo(p, khoa, co + 1);
			Chu.chat(p, "Nhặt được chìa vùng " + Vung.ten(vung) + " (" + (co + 1) + "/" + giu + "). Mở rương khoá trong công trình ở vùng này.", ChatFormatting.GOLD);
		});
		k.dungKhoi((p, tay, hit) -> {
			BlockPos o = hit.getBlockPos();
			// phễu đặt dưới rương khoá sẽ hút đồ mà không cần chìa
			var cam = p.getItemInHand(tay).getItem();
			if (!p.isCreative() && (cam == net.minecraft.world.item.Items.HOPPER || cam == net.minecraft.world.item.Items.HOPPER_MINECART)
				&& (khoaLai(k, p.level(), o.above()) || khoaLai(k, p.level(), o.relative(hit.getDirection()).above()))) {
				Chu.nhanh(p, "Rương phía trên đang khoá, không đặt phễu ở đây được.", ChatFormatting.YELLOW);
				return InteractionResult.FAIL;
			}
			// ngồi khom mà cầm đồ ở một trong hai tay thì game không mở rương, nên không được tốn chìa
			boolean chiDat = p.isSecondaryUseActive() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty());
			if (p.isCreative() || chiDat || Guc.dangGuc(p) || !khoaLai(k, p.level(), o)) return InteractionResult.PASS;
			String vung = vung(p.level(), o);
			long co = HoSo.docSo(p, k.khoa(vung));
			if (co <= 0) {
				Chu.nhanh(p, "Rương khoá. Cần chìa vùng " + Vung.ten(vung) + ": hạ tinh nhuệ hoặc quái quanh đây.", ChatFormatting.YELLOW);
				p.level().playSound(null, o, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
				return InteractionResult.FAIL;
			}
			HoSo.ghiSo(p, k.khoa(vung), co - 1);
			var khoi = p.level().getBlockState(o);
			k.soTheGioi().addProperty(ma(p.level(), o), true);
			if (khoi.getBlock() instanceof ChestBlock && khoi.getValue(ChestBlock.TYPE) != ChestType.SINGLE) k.soTheGioi().addProperty(ma(p.level(), ChestBlock.getConnectedBlockPos(o, khoi)), true);
			k.ghi();
			Chu.chat(p, "Chìa xoay, rương mở.", ChatFormatting.GREEN);
			return InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((w, ai, o, khoi, be) -> {
			try {
				// chỉ giữ nửa còn đồ của game: rương người chơi ghép sát vào vẫn phá được
				if (!(ai instanceof ServerPlayer p) || !k.bat() || p.isCreative() || !conLoot(p.level(), o) || !khoaLai(k, p.level(), o)) return true;
				Chu.nhanh(p, "Rương đang khoá, mở bằng chìa vùng rồi mới phá được.", ChatFormatting.YELLOW);
				return false;
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] ruong khoa loi khi pha", e);
				return true;
			}
		});
		Noi.CHAN_NO.add((w, o) -> k.bat() && khoaLai(k, w, o)); // nổ cũng không lấy được đồ khi chưa có chìa
		k.moiNguoi(20, p -> {
			if (CongTrinhDang.noi(p, p.blockPosition()) == null) return;
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
				var chunk = p.level().getChunkSource().getChunkNow(p.chunkPosition().x() + x, p.chunkPosition().z() + z);
				if (chunk == null) continue;
				for (BlockPos o : java.util.List.copyOf(chunk.getBlockEntities().keySet())) if (o.distSqr(p.blockPosition()) < 144 && khoaLai(k, p.level(), o))
					p.level().sendParticles(p, net.minecraft.core.particles.ParticleTypes.WAX_ON, false, false, o.getX() + 0.5, o.getY() + 1.1, o.getZ() + 0.5, 4, 0.3, 0.15, 0.3, 0);
			}
		});
		k.trang("minecraft:trial_key", (p, man) -> {
			man.them(Khoi.dong("Rương đôi và một số rương trong công trình bị khoá (có đốm sáng vàng). Hạ tinh nhuệ thì chắc chắn rơi chìa, quái thường thì thỉnh thoảng."));
			man.them(Khoi.dong("Chìa theo vùng, giữ tối đa " + giu + " mỗi vùng, nhặt tối đa " + tran + " chìa mỗi giờ chơi."));
			for (String v : Vung.TAT) if (HoSo.docSo(p, k.khoa(v)) > 0) man.them(Khoi.muc("Chìa " + Vung.ten(v) + ": " + HoSo.docSo(p, k.khoa(v))).mau("gold"));
		}, (p, nut) -> {});
	}

	/** Còn khoá: rương chưa ai mở (còn bảng loot nên không phải rương người chơi), thuộc loại lớn, nằm trong công trình. Rương đôi xét cả hai nửa. */
	private static boolean khoaLai(KhungCoChe k, ServerLevel w, BlockPos o) {
		var khoi = w.getBlockState(o);
		if (!(khoi.getBlock() instanceof ChestBlock)) return false;
		boolean doi = khoi.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
		BlockPos ben = doi ? ChestBlock.getConnectedBlockPos(o, khoi) : o; // không xét cả hai nửa thì ghép rương vào là mở lọt
		return (conLoot(w, o) || conLoot(w, ben)) && lon(doi, o.asLong(), Math.max(1, k.nguyen("moi", 3)))
			&& !k.soTheGioi().has(ma(w, o)) && !k.soTheGioi().has(ma(w, ben)) && CongTrinhDang.noi(w, o) != null;
	}

	/** Rương còn đồ game sinh sẵn chưa ai lấy. Rương Lootr giữ bảng loot mãi nên hỏi thêm đã có ai mở chưa. */
	private static boolean conLoot(ServerLevel w, BlockPos o) {
		if (!(w.getBlockEntity(o) instanceof RandomizableContainerBlockEntity r) || r.getLootTable() == null) return false;
		return !(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("lootr")
			&& r instanceof noobanidus.mods.lootr.common.api.data.blockentity.ILootrBlockEntity l && l.hasBeenOpened());
	}

	private static String ma(ServerLevel w, BlockPos o) { return w.dimension().identifier() + "|" + o.asLong(); }

	private static String vung(ServerLevel w, BlockPos o) {
		return vungTai(w.dimension().identifier().toString(), w.getBiome(o).unwrapKey().map(x -> x.identifier().toString()).orElse(""), o.getY());
	}

	/**
	 * Vùng của chìa và rương, không theo giờ và không theo mái che: rương trong nhà phải cùng vùng với quái ngoài sân,
	 * chìa nhặt ban đêm vẫn mở được rương ban ngày.
	 */
	static String vungTai(String chieu, String bio, int y) { return Vung.theo(chieu, bio, y, y >= 40, false); }

	/** Rương đôi luôn khoá; rương đơn thì một trên moi, theo toạ độ nên không đổi. */
	static boolean lon(boolean doi, long toaDo, int moi) { return doi || Math.floorMod(Long.hashCode(toaDo * 0x9E3779B97F4A7C15L), moi) == 0; }

	/** Tinh nhuệ chắc chắn rơi; quái thường theo tỉ lệ, trượt đủ chac - 1 lần thì lần này rơi. */
	static boolean rot(boolean tinh, double rut, double ti, long truot, int chac) { return tinh || Mon2.trung(rut, ti, truot, chac); }
}
