package quantri;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;

/** Dựng lại thư mục từ stdin: [8 byte cỡ mục lục][mục lục][các gói nối tiếp]. Mọi khối đều được kiểm mã băm. */
public final class Restore {
	private record Op(long off, int packed, int len, String hash, String file, long at) {}

	private Restore() {}

	public static void main(String[] args) throws Exception {
		System.out.println(dung(Path.of(args[0]), System.in));
	}

	/** Dựng lại vào thư mục root từ một luồng cùng dạng với stdin; trả một dòng tóm tắt. */
	static String dung(Path thuMuc, java.io.InputStream nguon) throws Exception {
		Path root = thuMuc.toAbsolutePath().normalize();
		DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(nguon, 1 << 20));
		int n = Math.toIntExact(in.readLong());
		byte[] raw = in.readNBytes(n);
		if (raw.length != n) throw new IOException("thiếu mục lục");
		Manifest m = Manifest.decode(raw);

		List<List<Op>> byPack = new ArrayList<>();
		for (int i = 0; i < m.packs.size(); i++) byPack.add(new ArrayList<>());
		for (var e : m.files.entrySet()) {
			Path p = root.resolve(e.getKey()).normalize();
			if (!p.startsWith(root)) throw new IOException("đường dẫn lạ: " + e.getKey());
			Files.createDirectories(p.getParent());
			long at = 0;
			for (Manifest.Block b : e.getValue().blocks) {
				byPack.get(b.pack()).add(new Op(b.off(), b.packed(), b.len(), b.hash(), e.getKey(), at));
				at += b.len();
			}
			if (at != e.getValue().size) throw new IOException("sai cỡ: " + e.getKey());
		}

		Map<String, RandomAccessFile> open = new HashMap<>();
		try {
			for (String f : m.files.keySet()) {
				RandomAccessFile r = new RandomAccessFile(root.resolve(f).toFile(), "rw");
				r.setLength(m.files.get(f).size);
				if (open.size() < 2000) open.put(f, r);
				else r.close();
			}
			byte[] data = new byte[Manifest.BLOCK];
			for (int i = 0; i < byPack.size(); i++) {
				List<Op> ops = byPack.get(i);
				ops.sort(Comparator.comparingLong(Op::off));
				long pos = 0;
				long last = -1;
				Inflater z = new Inflater();
				for (Op o : ops) {
					if (o.off != last) {
						in.skipNBytes(o.off - pos);
						byte[] packed = in.readNBytes(o.packed);
						if (packed.length != o.packed) throw new IOException("gói bị cụt: " + m.packs.get(i).name());
						pos = o.off + o.packed;
						last = o.off;
						z.reset();
						z.setInput(packed);
						int got = 0;
						while (got < o.len) {
							int k = z.inflate(data, got, o.len - got);
							if (k == 0) throw new IOException("khối hỏng trong " + m.packs.get(i).name());
							got += k;
						}
						if (!Manifest.hash(data, o.len).equals(o.hash)) throw new IOException("sai mã băm trong " + m.packs.get(i).name());
					}
					RandomAccessFile r = open.get(o.file);
					if (r != null) {
						r.seek(o.at);
						r.write(data, 0, o.len);
					} else {
						try (var one = new RandomAccessFile(root.resolve(o.file).toFile(), "rw")) {
							one.seek(o.at);
							one.write(data, 0, o.len);
						}
					}
				}
				z.end();
				in.skipNBytes(m.packs.get(i).size() - pos);
			}
		} finally {
			for (RandomAccessFile r : open.values()) r.close();
		}
		for (var e : m.files.entrySet()) Files.setLastModifiedTime(root.resolve(e.getKey()), FileTime.fromMillis(e.getValue().mtime));
		Files.write(root.resolve(Manifest.LAST), raw);
		return "khoi phuc xong: " + m.files.size() + " tep, " + m.packs.size() + " goi";
	}
}
