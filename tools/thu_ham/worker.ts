// Worker thử đường hầm trên máy: đúng mã src/duongham.ts, phía game là một cổng TCP cục bộ (?cong=). Kiểu cũ giữ như bản 1.5.1 để so.
import { connect } from "cloudflare:sockets";
import { DurableObject } from "cloudflare:workers";
import { KIEU, SoPhien, type Dau, type Noi } from "../../src/duongham";

interface Env { MC: DurableObjectNamespace<ThuHam> }
export default { fetch: (r: Request, env: Env) => env.MC.getByName("thu").fetch(r) };

export class ThuHam extends DurableObject<Env> {
	private so = new Map<string, SoPhien>();
	async fetch(r: Request): Promise<Response> {
		const [, dau, sau] = new URL(r.url).pathname.split("/"), cong = sau ?? dau!;
		if (dau === "quen") { this.so.delete(cong); return new Response("da quen"); } // như Durable Object vừa khởi động lại
		const [client, ws] = Object.values(new WebSocketPair()) as [WebSocket, WebSocket];
		ws.binaryType = "arraybuffer";
		ws.accept();
		if (dau !== "workercu" && r.headers.get("sec-websocket-protocol") === KIEU) {
			let s = this.so.get(cong);
			if (!s) this.so.set(cong, s = new SoPhien((d) => this.noi(cong, d)));
			s.vao(ws);
			return new Response(null, { status: 101, webSocket: client, headers: { "sec-websocket-protocol": KIEU } });
		}
		const noi = this.noi(cong, { send: (b) => ws.send(b), cho: async () => undefined, dong: () => { try { ws.close(1000); } catch { /* đã đóng */ } } });
		ws.addEventListener("message", (e) => { if (e.data instanceof ArrayBuffer) noi.nhan(new Uint8Array(e.data)); else noi.dong(); });
		ws.addEventListener("close", () => noi.dong());
		ws.addEventListener("error", () => noi.dong());
		return new Response(null, { status: 101, webSocket: client });
	}
	private noi(cong: string, dau: Dau): Noi {
		const s = connect("127.0.0.1:" + cong), w = s.writable.getWriter();
		let mo = true;
		const dong = () => { if (mo) { mo = false; dau.dong(); s.close().catch(() => undefined); } };
		this.ctx.waitUntil((async () => {
			try {
				const r = (s.readable as ReadableStream<Uint8Array>).getReader();
				for (let x = await r.read(); !x.done && mo; x = await r.read()) { dau.send(x.value); await dau.cho(); }
			} catch { /* mất kết nối */ }
			dong();
		})());
		return { nhan: (b) => { if (mo) w.write(b).catch(dong); }, dong };
	}
}
