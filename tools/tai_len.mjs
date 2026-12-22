// Đưa zip mod lên R2 theo từng phần (wrangler r2 object put chỉ nhận dưới 300 MB). Bản cũ vẫn tải được cho tới khi phần cuối xong.
// Dùng: node tools/tai_len.mjs [--thu]      --thu: gửi thử 2 phần rồi huỷ, không đổi gì trong kho
import { open } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { getPlatformProxy } from "wrangler";

const TEN = "mods-cho-ban-be.zip", PHAN = 16 * 1024 * 1024, LUONG = 4;
const thu = process.argv.includes("--thu");
const tep = await open(fileURLToPath(new URL(`../${TEN}`, import.meta.url)));
const { env, dispose } = await getPlatformProxy({ configPath: fileURLToPath(new URL("tai_len.jsonc", import.meta.url)), persist: false });
let goi, loi;
try {
	const dai = (await tep.stat()).size, so = Math.ceil(dai / PHAN);
	goi = await env.KHO.createMultipartUpload(thu ? "thu/" + TEN : TEN, { httpMetadata: { contentType: "application/zip" } });
	const xong = [], can = thu ? Math.min(2, so) : so;
	let ke = 0;
	const lam = async () => {
		while (ke < can) {
			const i = ke++, b = Buffer.alloc(Math.min(PHAN, dai - i * PHAN));
			await tep.read(b, 0, b.length, i * PHAN);
			for (let lan = 1; ; lan++) {
				try { xong[i] = await goi.uploadPart(i + 1, b.buffer.slice(b.byteOffset, b.byteOffset + b.length)); break; }
				catch (e) { if (lan === 4) throw e; }
			}
			console.log(`phan ${i + 1}/${so}`);
		}
	};
	await Promise.all(Array.from({ length: LUONG }, lam));
	if (thu) { await goi.abort(); goi = null; console.log("THU OK: da gui", can, "phan roi huy"); }
	else {
		const o = await goi.complete(xong.map((p) => ({ partNumber: p.partNumber, etag: p.etag })));
		goi = null;
		if (o.size !== dai) throw new Error(`kho ghi ${o.size}, tep that ${dai}`);
		console.log(`XONG ${TEN}: ${dai} byte, etag ${o.httpEtag}`);
	}
} catch (e) { loi = e; } finally {
	if (goi) await goi.abort().catch(() => {});
	await tep.close();
	await dispose();
}
if (loi) { console.error("LOI", loi); process.exit(1); }
