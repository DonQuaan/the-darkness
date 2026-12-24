package dqruong;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Ô rương theo cột x 6 hàng, túi đồ người chơi canh giữa bên dưới. */
final class RuongMenu extends AbstractContainerMenu {
	/** Gói bấm ô chỉ chở được 128 ô đổi; rương netherite có 144 ô nên lượt kéo (chế độ sáng tạo) phải dừng ở đó. */
	static final int KEO_TOI_DA = 128;
	private int keo;
	final Bac bac;
	final Container ruong;

	/** Phía người chơi: kho tạm, game đổ đồ vào sau. */
	RuongMenu(Bac bac, int id, Inventory tui) {
		this(bac, id, tui, new SimpleContainer(bac.soO()));
	}

	RuongMenu(Bac bac, int id, Inventory tui, Container ruong) {
		super(bac.menu, id);
		checkContainerSize(ruong, bac.soO());
		this.bac = bac;
		this.ruong = ruong;
		ruong.startOpen(tui.player);
		for (int y = 0; y < Bac.HANG; y++)
			for (int x = 0; x < bac.cot; x++) addSlot(new Slot(ruong, y * bac.cot + x, bac.ruongX() + x * 18, 18 + y * 18, Slot.Section.CONTAINER));
		addStandardInventorySlots(tui, bac.tuiX(), 18 + Bac.HANG * 18 + 13);
	}

	@Override
	public void clicked(int o, int nut, ContainerInput kieu, Player ai) {
		// cả client lẫn server cùng bỏ ô thứ 129 trở đi nên hai bên khớp nhau
		if (kieu == ContainerInput.QUICK_CRAFT) {
			int buoc = getQuickcraftHeader(nut);
			if (buoc == QUICKCRAFT_HEADER_START) keo = 0;
			else if (buoc == QUICKCRAFT_HEADER_CONTINUE && ++keo > KEO_TOI_DA) return;
		}
		super.clicked(o, nut, kieu, ai);
	}

	@Override
	public boolean stillValid(Player ai) {
		return ruong.stillValid(ai);
	}

	@Override
	public ItemStack quickMoveStack(Player ai, int i) {
		Slot o = slots.get(i);
		if (!o.hasItem()) return ItemStack.EMPTY;
		ItemStack mon = o.getItem(), truoc = mon.copy();
		int n = bac.soO();
		if (!(i < n ? moveItemStackTo(mon, n, slots.size(), true) : moveItemStackTo(mon, 0, n, false))) return ItemStack.EMPTY;
		if (mon.isEmpty()) o.setByPlayer(ItemStack.EMPTY);
		else o.setChanged();
		return truoc;
	}

	@Override
	public void removed(Player ai) {
		super.removed(ai);
		ruong.stopOpen(ai);
	}
}
