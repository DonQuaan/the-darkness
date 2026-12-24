package dqruong;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Kho chuẩn của game: phễu, comparator, tên đe, khoá, rơi đồ khi phá đều do lớp cha lo. */
final class RuongBlockEntity extends BaseContainerBlockEntity implements ExtendedMenuProvider<Unit> {
	private NonNullList<ItemStack> items;

	final ContainerOpenersCounter dem = new ContainerOpenersCounter() {
		@Override
		protected void onOpen(Level w, BlockPos p, BlockState s) {
			keu(SoundEvents.COPPER_CHEST_OPEN);
		}

		@Override
		protected void onClose(Level w, BlockPos p, BlockState s) {
			keu(SoundEvents.COPPER_CHEST_CLOSE);
		}

		@Override
		protected void openerCountChanged(Level w, BlockPos p, BlockState s, int truoc, int sau) {}

		@Override
		public boolean isOwnContainer(Player ai) {
			return ai.containerMenu instanceof RuongMenu m && m.ruong == RuongBlockEntity.this;
		}
	};

	RuongBlockEntity(BlockPos p, BlockState s) {
		super(DqRuong.loai, p, s);
		items = NonNullList.withSize(bac().soO(), ItemStack.EMPTY);
	}

	private Bac bac() {
		return ((RuongBlock) getBlockState().getBlock()).bac;
	}

	private void keu(SoundEvent tieng) {
		level.playSound(null, worldPosition, tieng, SoundSource.BLOCKS, 0.5F, level.getRandom().nextFloat() * 0.1F + 0.9F);
	}

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> moi) {
		items = moi;
	}

	@Override
	protected Component getDefaultName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	protected void loadAdditional(ValueInput vao) {
		super.loadAdditional(vao);
		items = NonNullList.withSize(bac().soO(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(vao, items);
	}

	@Override
	protected void saveAdditional(ValueOutput ra) {
		super.saveAdditional(ra);
		ContainerHelper.saveAllItems(ra, items);
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory tui) {
		return new RuongMenu(bac(), id, tui, this);
	}

	@Override
	public Unit getScreenOpeningData(ServerPlayer ai) {
		return Unit.INSTANCE;
	}

	@Override
	public void startOpen(ContainerUser ai) {
		if (!remove && !ai.getLivingEntity().isSpectator())
			dem.incrementOpeners(ai.getLivingEntity(), level, worldPosition, getBlockState(), ai.getContainerInteractionRange());
	}

	@Override
	public void stopOpen(ContainerUser ai) {
		if (!remove && !ai.getLivingEntity().isSpectator()) dem.decrementOpeners(ai.getLivingEntity(), level, worldPosition, getBlockState());
	}

	void kiemNguoiMo() {
		if (!remove) dem.recheckOpeners(level, worldPosition, getBlockState());
	}
}
