/** Trang tải mod files.example.com: trang web và file nhỏ lấy từ tai/ (tools/goi_cai.py), file zip lớn lấy từ R2. */
interface EnvTai {
	TAI: Fetcher;
	KHO: R2Bucket;
	MC: Fetcher; // Worker your-game-worker: trang bản đồ công khai và /bd/*
}

const ZIP = "mods-cho-ban-be.zip";
const KHONG_CO = `<!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Không có trang này</title><link rel="icon" href="/favicon.svg" type="image/svg+xml">
<style>body{margin:0;padding:15vh 1.25rem;text-align:center;font:17px/1.6 system-ui,"Segoe UI",sans-serif;background:#fff;color:#111}a{color:inherit}@media(prefers-color-scheme:dark){body{background:#111;color:#eee}}</style>
<h1>Không có trang này</h1><p>Địa chỉ gõ sai hoặc trang đã đổi.</p><p><a href="/">Về trang tải mod</a></p></html>`;
const BAN_DO = /^\/(ban-do(\/ct\.json)?|bd\/[a-z]+)$/; // không có /api: khu quản trị không mở ở tên miền này
const TAI_XUONG = /\/([\w.+-]+\.(?:bat|ps1|mrpack|zip|jar))$/;

export default {
	async fetch(request: Request, env: EnvTai): Promise<Response> {
		if (request.method !== "GET" && request.method !== "HEAD") return new Response(null, { status: 405, headers: { allow: "GET, HEAD" } });
		const url = new URL(request.url);
		if (url.protocol === "http:" && url.hostname.endsWith(".example.com")) { // file cài phải đi qua https để không bị tráo giữa đường
			url.protocol = "https:";
			return Response.redirect(url.href, 301);
		}
		const duong = url.pathname;
		if (duong === "/ban-do/") return Response.redirect(url.origin + "/ban-do" + url.search, 301);
		if (BAN_DO.test(duong)) {
			if (url.searchParams.has("qt")) return Response.redirect(url.origin + "/ban-do", 302);
			// chỉ chuyển địa chỉ và IP người gọi (để giới hạn tần suất): khoá hay cookie gửi kèm không đi qua cửa này
			const ip = request.headers.get("cf-connecting-ip");
			return env.MC.fetch(new Request(url, { method: request.method, headers: ip ? { "cf-connecting-ip": ip } : {} }));
		}
		const res = duong === `/${ZIP}` ? await tuKho(request, env.KHO) : await env.TAI.fetch(request);
		const out = res.status === 404 ? new Response(KHONG_CO, { status: 404, headers: { "content-type": "text/html; charset=utf-8" } }) : new Response(res.body, res);
		out.headers.set("cache-control", "no-cache"); // luôn hỏi lại để có bộ mod mới nhất
		out.headers.set("x-content-type-options", "nosniff");
		out.headers.set("x-robots-tag", "noindex");
		const ten = TAI_XUONG.exec(duong)?.[1];
		if (ten && res.ok) {
			out.headers.set("content-type", "application/octet-stream");
			out.headers.set("content-disposition", `attachment; filename="${ten}"`);
		}
		return out;
	},
} satisfies ExportedHandler<EnvTai>;

/** Có Range để mạng rớt giữa chừng vẫn tải tiếp được. */
async function tuKho(request: Request, kho: R2Bucket): Promise<Response> {
	const co = await kho.head(ZIP);
	if (!co) return new Response("Chưa có file này.", { status: 404 });
	const dau = new Headers({ etag: co.httpEtag, "accept-ranges": "bytes" });
	if (request.headers.get("if-none-match")?.includes(co.httpEtag)) return new Response(null, { status: 304, headers: dau });
	const neu = request.headers.get("if-range");
	const khuc = request.method === "GET" && (!neu || neu === co.httpEtag) ? docKhuc(request.headers.get("range"), co.size) : null;
	if (khuc === "sai") {
		dau.set("content-range", `bytes */${co.size}`);
		return new Response(null, { status: 416, headers: dau });
	}
	dau.set("content-length", String(khuc ? khuc.length : co.size));
	if (request.method === "HEAD") return new Response(null, { headers: dau });
	const tep = await kho.get(ZIP, { onlyIf: { etagMatches: co.etag }, ...(khuc && { range: khuc }) });
	if (!tep || !("body" in tep)) return new Response("File vừa được cập nhật, tải lại nhé.", { status: 503, headers: { "retry-after": "2" } });
	if (khuc) dau.set("content-range", `bytes ${khuc.offset}-${khuc.offset + khuc.length - 1}/${co.size}`);
	return new Response(tep.body, { status: khuc ? 206 : 200, headers: dau });
}

/** null = trả cả file (không có Range, hoặc dạng nhiều khúc không hỗ trợ); "sai" = ngoài phạm vi file. */
export function docKhuc(range: string | null, size: number): { offset: number; length: number } | "sai" | null {
	const m = /^bytes=(\d*)-(\d*)$/.exec(range ?? "");
	if (!m || (!m[1] && !m[2])) return null;
	const dau = m[1] ? Number(m[1]) : Math.max(0, size - Number(m[2]));
	const cuoi = m[1] && m[2] ? Math.min(Number(m[2]), size - 1) : size - 1;
	return dau > cuoi ? "sai" : { offset: dau, length: cuoi - dau + 1 };
}
