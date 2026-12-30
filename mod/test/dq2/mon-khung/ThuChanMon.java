package dq2vukhi;

import chung.Kiem;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Bàn thật của game (đá mài) và một bàn chế tạo dựng tay: có món 2.0 thì ô kết quả trống ngay trong lượt báo thay đổi; đồ thường không bị đụng. */
public class ThuChanMon {
	/** Lưới 2x2 luôn cho ra một viên kim cương khi có đồ ở lưới, thêm một ô rương ngoài lưới. */
	private static final class BanGia extends AbstractContainerMenu {
		private final ResultContainer ra = new ResultContainer();
		private final TransientCraftingContainer luoi = new TransientCraftingContainer(this, 2, 2);

		BanGia() {
			super(null, 0);
			addSlot(new ResultSlot(null, luoi, ra, 0, 0, 0));
			for (int i = 0; i < 4; i++) addSlot(new Slot(luoi, i, 0, 0, Slot.Section.INPUT));
			addSlot(new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.CONTAINER));
		}

		@Override
		public void slotsChanged(net.minecraft.world.Container c) {
			ra.setItem(0, luoi.isEmpty() ? ItemStack.EMPTY : new ItemStack(Items.DIAMOND));
		}

		@Override
		public ItemStack quickMoveStack(Player p, int o) {
			return ItemStack.EMPTY;
		}

		@Override
		public boolean stillValid(Player p) {
			return true;
		}
	}

	private static GrindstoneMenu daMai(ItemStack tren, ItemStack duoi, boolean nghe) {
		GrindstoneMenu m = new GrindstoneMenu(1, new Inventory(null, new EntityEquipment()));
		if (nghe) m.addSlotListener(new ChanMon.Canh(null));
		m.getSlot(0).set(tren.copy());
		m.getSlot(1).set(duoi.copy());
		m.broadcastChanges();
		return m;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		HolderLookup.Provider tra = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(tra).forEach(x -> x.apply());
		ItemStack cuoc = DungMon2.tao("cuoc_nghe_mach", 0, tra);
		cuoc.setDamageValue(500);
		ItemStack thuong = new ItemStack(cuoc.getItem());
		thuong.setDamageValue(500);

		// đá mài tự báo thay đổi ngay khi tính xong, nên đối chứng bằng một bàn không có người nghe
		GrindstoneMenu khongNghe = daMai(thuong, cuoc, false), thuongThuong = daMai(thuong, thuong, true), coMon = daMai(thuong, cuoc, true);
		Kiem.dung("da mai: khong canh thi mon 2.0 bi mai mat (doi chung)", khongNghe.getSlot(2).hasItem(), khongNghe.getSlot(2).getItem());
		Kiem.dung("da mai: do thuong van mai duoc", thuongThuong.getSlot(2).hasItem(), thuongThuong.getSlot(2).getItem());
		Kiem.dung("da mai: co mon 2.0 thi khong ra gi, nguyen lieu con nguyen", !coMon.getSlot(2).hasItem() && ItemStack.matches(coMon.getSlot(1).getItem(), cuoc) && ItemStack.matches(coMon.getSlot(0).getItem(), thuong), coMon.getSlot(2).getItem());

		BanGia b = new BanGia();
		b.addSlotListener(new ChanMon.Canh(null));
		Kiem.dung("ban che tao nhan ra o ket qua", ChanMon.oRa(b) == 0, ChanMon.oRa(b));
		b.getSlot(5).set(cuoc.copy());
		b.getSlot(1).set(thuong.copy());
		b.broadcastChanges();
		Kiem.dung("che tao: mon 2.0 nam ngoai luoi thi khong chan", b.getSlot(0).hasItem(), b.getSlot(0).getItem());
		b.getSlot(3).set(cuoc.copy());
		b.broadcastChanges();
		Kiem.dung("che tao: mon 2.0 trong luoi thi o ket qua trong", !b.getSlot(0).hasItem() && b.getSlot(3).hasItem(), b.getSlot(0).getItem());
		b.slotsChanged(null);
		b.broadcastChanges();
		Kiem.dung("che tao: game tinh lai ket qua thi van bi chan", !b.getSlot(0).hasItem(), b.getSlot(0).getItem());
		b.getSlot(3).set(ItemStack.EMPTY);
		b.broadcastChanges();
		Kiem.dung("che tao: lay mon ra thi che tao lai duoc", b.getSlot(0).hasItem(), b.getSlot(0).getItem());

		// máy chế tạo thật của game: không ai bấm lấy kết quả, nên món phải ra khỏi ô vào ngay trong lượt báo
		CrafterMenu may = new CrafterMenu(1, new Inventory(null, new EntityEquipment()));
		may.getSlot(2).set(cuoc.copy());
		may.getSlot(4).set(thuong.copy());
		var ra = ChanMon.layMon(may);
		Kiem.dung("may che tao: chi lay mon 2.0 ra, con nguyen dau va do ben", ra.size() == 1 && ItemStack.matches(ra.get(0), cuoc) && !may.getSlot(2).hasItem() && ItemStack.matches(may.getSlot(4).getItem(), thuong), ra);
		Kiem.dung("may che tao: lay lan nua thi khong nhan doi", ChanMon.layMon(may).isEmpty(), "");
		may.addSlotListener(new ChanMon.Canh(null));
		may.getSlot(8).set(cuoc.copy());
		may.broadcastChanges();
		Kiem.dung("may che tao: dang canh thi mon vua bo vao o cuoi bi lay ra ngay", !may.getSlot(8).hasItem() && may.getSlot(4).hasItem(), may.getSlot(8).getItem());
		Kiem.dung("ban khac thi khong lay mon ra khoi o", ChanMon.layMon(coMon).isEmpty() && coMon.getSlot(1).hasItem(), "");

		ItemStack day = new ItemStack(Items.LEAD);
		Kiem.dung("day dat thuong van buoc thu duoc, cuoc 2.0 khong bi coi la day dat", !ChanMon.laDayDat(day) && !ChanMon.laDayDat(cuoc) && !ChanMon.laDayDat(ItemStack.EMPTY), "");
		day.set(DataComponents.CUSTOM_DATA, cuoc.get(DataComponents.CUSTOM_DATA));
		Kiem.dung("mon 2.0 nen day dat thi nhan ra", ChanMon.laDayDat(day), day);

		Set<Long> tui = new HashSet<>();
		Kiem.dung("trung seri: mon dau giu, mon sau bo", !ChanMon.trung(tui, 7) && !ChanMon.trung(tui, 8) && ChanMon.trung(tui, 7), tui);
		Kiem.dung("mon khong ghi seri khong bi coi la trung", !ChanMon.trung(tui, 0) && !ChanMon.trung(tui, 0), tui);
		Kiem.xong();
	}
}
