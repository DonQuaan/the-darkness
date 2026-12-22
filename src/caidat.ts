/** Trang cài mod một lần bấm (setup.example.com) và lời báo cho người vào bằng bộ mod cũ. */
export const CAI_HOST = "setup.example.com";
const LINK = `https://${CAI_HOST}`;

/** Trả về null khi yêu cầu không thuộc trang cài mod. */
export async function trangCai(request: Request, tai: Fetcher): Promise<Response | null> {
	const url = new URL(request.url);
	if (url.hostname !== CAI_HOST) return null;
	if (request.method !== "GET" && request.method !== "HEAD") return new Response(null, { status: 405 });
	const res = await tai.fetch(request);
	const out = new Response(res.body, res);
	out.headers.set("cache-control", "no-cache"); // luôn lấy danh sách mod mới nhất
	out.headers.set("x-content-type-options", "nosniff");
	if (url.pathname.endsWith(".bat")) {
		out.headers.set("content-type", "application/octet-stream");
		out.headers.set("content-disposition", 'attachment; filename="CaiMod-DQ.bat"');
	}
	return out;
}

// ---------- Trả lời bằng giao thức Minecraft ----------
function varint(n: number): number[] {
	const out: number[] = [];
	do {
		out.push((n & 127) | (n > 127 ? 128 : 0));
		n >>>= 7;
	} while (n);
	return out;
}

function packet(id: number, body: number[] | Uint8Array): Uint8Array {
	return Uint8Array.from([...varint(body.length + 1), id, ...body]);
}

function chuoi(s: string): number[] {
	const b = new TextEncoder().encode(s);
	return [...varint(b.length), ...b];
}

/** Đọc các gói tin đầu; undefined = chưa nhận đủ. */
function goiTin(d: Uint8Array): { id: number; body: Uint8Array }[] {
	const out: { id: number; body: Uint8Array }[] = [];
	for (let at = 0; at < d.length; ) {
		let len = 0, i = at, shift = 0;
		for (;;) {
			if (i >= d.length || shift > 14) return out;
			const b = d[i++]!;
			len |= (b & 127) << shift;
			shift += 7;
			if (b < 128) break;
		}
		if (len < 1 || i + len > d.length) return out;
		out.push({ id: d[i]!, body: d.subarray(i + 1, i + len) });
		at = i + len;
	}
	return out;
}

/**
 * Mod đường hầm bản cũ không gửi mã gói: thay vì để game báo lỗi khó hiểu, trả lời luôn là cần cập nhật và cho đường dẫn.
 * Hiện ở danh sách server (ping) và ở màn hình bị ngắt kết nối (đăng nhập).
 */
export function baoCapNhat(): Response {
	const [client, ws] = Object.values(new WebSocketPair()) as [WebSocket, WebSocket];
	ws.binaryType = "arraybuffer";
	ws.accept();
	let nhan = new Uint8Array(0);
	let xong = 0;
	const hen = setTimeout(() => ws.close(1000), 15_000);
	ws.addEventListener("close", () => clearTimeout(hen));
	ws.addEventListener("message", (e) => {
		if (!(e.data instanceof ArrayBuffer) || nhan.length + e.data.byteLength > 4096) return ws.close(1009);
		const them = new Uint8Array(nhan.length + e.data.byteLength);
		them.set(nhan);
		them.set(new Uint8Array(e.data), nhan.length);
		nhan = them;
		const ds = goiTin(nhan);
		const bat = ds[0];
		if (!bat || bat.id !== 0) return;
		const kieu = bat.body[bat.body.length - 1]; // 1 = ping, 2 = đăng nhập
		for (; xong < ds.length; xong++) {
			if (xong === 0) continue;
			const g = ds[xong]!;
			if (kieu !== 1) {
				const loi = [
					{ text: "Bộ mod của bạn đã cũ.\n\n", color: "yellow" },
					{ text: "Mở trình duyệt, vào ", color: "white" },
					{ text: CAI_HOST, color: "aqua", underlined: true },
					{ text: "\nrồi chạy file vừa tải. Nó tự cài hết cho bạn.", color: "white" },
				];
				ws.send(packet(0, chuoi(JSON.stringify(loi))));
				return ws.close(1000);
			}
			if (g.id === 0) {
				ws.send(packet(0, chuoi(JSON.stringify({
					version: { name: "Cần cập nhật mod", protocol: -1 },
					players: { max: 0, online: 0 },
					description: { text: `Bộ mod đã cũ. Cập nhật tại ${LINK}`, color: "yellow" },
				}))));
			} else if (g.id === 1) ws.send(packet(1, g.body));
		}
	});
	return new Response(null, { status: 101, webSocket: client });
}
