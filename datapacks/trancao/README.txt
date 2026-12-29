Trần xây y 1023 / Build height y 1023

Tiếng Việt. Datapack tuỳ chọn, không kèm sẵn trong gói. Nâng trần xây của thế giới thường từ y 319 lên y 1023; đáy và địa hình không đổi. Sao lưu thế giới, chép thư mục trancao vào <thế giới>/datapacks/, rồi mở lại thế giới. Người chơi không phải cài gì. Riêng server dựng bằng Dockerfile của kho mã nguồn thì gói này bật sẵn: không muốn thì xoá thư mục trancao trước lần dựng đầu.
Bật rồi thì không được gỡ, không được hạ, không được tắt bằng /datapack disable: mọi khối trên trần mới sẽ mất. Mod The Darkness (từ bản có TranCao) từ chối mở thế giới nếu trần thấp hơn lần trước.

English. Optional datapack, not bundled. Raises the Overworld build limit from y 319 to y 1023; the floor and the terrain stay the same. Back up the world, copy the trancao folder into <world>/datapacks/, then reopen the world. Players need nothing on their side. A server built with the Dockerfile from the source repository enables this pack by default: delete the trancao folder before the first build if you do not want it.
Once enabled, never remove it, never lower it and never turn it off with /datapack disable: every block above the new limit would be deleted. The Darkness (from the version that has TranCao) refuses to open a world with a lower limit than last time.
