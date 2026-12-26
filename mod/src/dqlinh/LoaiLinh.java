package dqlinh;

/** 15 loại hồn: 12 món huyền thoại theo mã dq_boss, rồi 3 loại món thường. */
enum LoaiLinh {
	MOC_TINH("moc_tinh", "Rìu Cổ Thụ", "Phá gỗ tự nhiên", "Rễ trói quái quanh mình", "minecraft:netherite_axe"),
	THO_MO("tho_mo", "Cuốc Tăng Ca", "Phá quặng bằng cuốc không có Mềm Tay", "Làm chậm và yếu quái quanh mình", "minecraft:netherite_pickaxe"),
	PHARAOH("pharaoh", "Kiếm Mặt Trời", "Hạ quái ở Nether", "Vệt nắng chém thẳng phía trước", "minecraft:golden_sword"),
	TUONG_QUAN("tuong_quan", "Mũ Tướng Quân", "Hạ quái khi có bạn ở gần", "Cả đội ở gần thêm sát thương", "minecraft:netherite_helmet"),
	HEO_VUONG("heo_vuong", "Quần Heo Vương", "Chịu đòn cận chiến của quái", "Húc tới trước, hất văng quái", "minecraft:netherite_leggings"),
	BANG_VUONG("bang_vuong", "Hài Băng Vực", "Đặt chân tới vùng đất mới", "Chạy nhanh, gỡ làm chậm và đóng băng", "minecraft:netherite_boots"),
	LOI_DIEU("loi_dieu", "Chuỳ Thiên Lôi", "Đập chuỳ từ trên cao", "Cú rơi kế tiếp gọi sét", "minecraft:mace"),
	HAI_VUONG("hai_vuong", "Đinh Ba Hải Vương", "Hạ quái dưới nước, câu cá khi cầm đinh ba tay kia", "Hồi máu cho người chơi ở gần", "minecraft:trident"),
	THACH_VE("thach_ve", "Khiên Thạch Vệ", "Đỡ đòn bằng khiên", "Dựng vách xoá đạn phía trước", "minecraft:shield"),
	NUOT_SANG("nuot_sang", "Thương Tĩnh Lặng", "Đánh trúng từ sau lưng", "Đòn kế lặp lại một lần", "minecraft:netherite_spear"),
	DIEM_VUONG("diem_vuong", "Áo Bào Diêm Vương", "Còn ít máu mà vẫn sống sót", "Hoàn lại một phần đòn vừa chịu", "minecraft:netherite_chestplate"),
	HU_KHONG("hu_khong", "Kiếm Hư Không", "Hạ quái ở The End", "Dịch chuyển ra sau lưng mục tiêu", "minecraft:netherite_sword"),
	THUONG_GAN("thuong_gan", "Vũ khí cận chiến thường", "Đánh quái", "", "minecraft:iron_sword"),
	THUONG_XA("thuong_xa", "Vũ khí tầm xa thường", "Đánh quái", "", "minecraft:bow"),
	THUONG_GIAP("thuong_giap", "Giáp và khiên thường", "Đánh quái", "", "minecraft:iron_chestplate");

	final String ma, ten, viec, chieu, icon;

	LoaiLinh(String ma, String ten, String viec, String chieu, String icon) {
		this.ma = ma;
		this.ten = ten;
		this.viec = viec;
		this.chieu = chieu;
		this.icon = icon;
	}

	boolean huyenThoai() {
		return ordinal() < THUONG_GAN.ordinal();
	}

	/** null nếu không có loại mang mã này. */
	static LoaiLinh theoMa(String ma) {
		for (LoaiLinh l : values()) if (l.ma.equals(ma)) return l;
		return null;
	}
}
