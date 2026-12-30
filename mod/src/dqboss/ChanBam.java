package dqboss;

import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Bấm chuột phải lên thân boss không được chạy việc gốc của loài thú làm thân: xương thuần sói boss (máu tối đa về 40), xô nước múc mất boss kỳ
 * giông hay cá nóc, leo lên lưng boss ngựa, buộc dây vào ghast hiền. Chặn chung ở đây cho cả boss gốc, boss dữ liệu, phân thân và hộ vệ.
 * Khung đánh của trận (VatCham, phiến đá của Pharaoh, cầu băng...) là thực thể Interaction, không phải sinh vật, nên không bị chặn.
 */
final class ChanBam {
	private ChanBam() {}

	/** loai: lớp của thực thể; the: thẻ của nó. Con của máy farm, thú trung lập và quái raid thường thì không thuộc phần này. */
	static boolean chan(Class<? extends Entity> loai, Collection<String> the) {
		if (!LivingEntity.class.isAssignableFrom(loai) || Player.class.isAssignableFrom(loai)) return false;
		for (String t : the) if (t.equals(DqBoss.THE) || t.startsWith(DqBoss.THE + ".") || t.equals("dqraid.boss")) return true;
		return false;
	}

	static InteractionResult bam(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (ai.isSpectator() || !chan(e.getClass(), e.entityTags())) return InteractionResult.PASS;
		if (ai instanceof ServerPlayer p && w instanceof ServerLevel sw) khopLai(p, sw, tay, e);
		return InteractionResult.FAIL;
	}

	/**
	 * Máy người chơi không thấy thẻ nên đã tự đoán là bấm được: trừ khúc xương trên tay, và với xô nước thì xoá luôn con boss khỏi màn hình của
	 * mình. Gửi lại đồ và cho hiện lại con boss, không thì người ấy đánh nhau với một con vô hình.
	 */
	private static void khopLai(ServerPlayer p, ServerLevel w, InteractionHand tay, Entity e) {
		ItemStack mon = p.getItemInHand(tay);
		if (mon.isEmpty()) return;
		boolean xo = e instanceof Bucketable b && e.isAlive() && b.canBePickedUpWithBucket(mon);
		if (!xo && mon.getMaxStackSize() == 1) {
			// vũ khí, cung, khiên: ngắm boss mà ra chiêu là qua đây liên tục, máy chỉ có thể đoán sai đúng ô đang cầm nên không gửi cả túi
			p.connection.send(p.getInventory().createInventoryUpdatePacket(tay == InteractionHand.MAIN_HAND ? p.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND));
			return;
		}
		p.containerMenu.sendAllDataToRemote(); // chồng nhiều món (xô vắt sữa dê) có thể đã thêm món mới vào ô khác trên hình
		if (!xo) return;
		w.getChunkSource().removeEntity(e); // chỉ thôi gửi hình tới các máy, thực thể vẫn ở nguyên trong thế giới
		w.getChunkSource().addEntity(e);
	}
}
