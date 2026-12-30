// Thử đường hầm khi mạng xấu, chạy hết trên máy này, khoảng 100 giây. Không đụng server thật.
//   tools/thu_ham/chay.sh                    chạy trọn: tự bật và tắt wrangler dev
//   node tools/thu_ham/thu.mjs <thư mục lớp hoặc jar của mod> <cổng wrangler dev> [cu|moi] [chữ trong tên ca]
// Mỗi ca: "game server" giả (TCP) <- Worker thử (đúng src/index.ts, container giả) <- proxy phá mạng <- Tunnel.java <- "game client" giả. Server gửi 140 KB/giây như lúc khám phá,
// hỏi còn đó không mỗi 15 giây và đá sau HAN giây không trả lời; client tự bỏ sau DOC giây không nhận gì. Đúng cách Minecraft làm.
import { spawn } from "node:child_process";
import net from "node:net";

const [, , LOP, WR, KIEU = "moi", LOC = ""] = process.argv;
const HAN = KIEU === "cu" ? 15 : 60, DOC = KIEU === "cu" ? 30 : 75;
const JAVA = process.env.JAVA ?? "C:/Program Files/Java/jdk-25.0.5/bin/java";
const doi = (ms) => new Promise((r) => setTimeout(r, ms)), T0 = Date.now(), giay = () => (Date.now() - T0) / 1000;
const byteThu = (i) => (Math.imul(i ^ (i >>> 13), 0x5bd1e995) >>> 11) & 255; // byte thứ i của dòng: biết ngay mất, lặp hay đảo
const mau = (tu, n) => { const b = Buffer.allocUnsafe(n); for (let i = 0; i < n; i++) b[i] = byteThu(tu + i); return b; };
const nghe = (f) => new Promise((r) => { const s = net.createServer(f); s.listen(0, "127.0.0.1", () => r(s.address().port)); });

// Khung của hai đầu giả: 1 byte loại (0 dữ liệu, 1 hỏi/trả lời, 2 lời đá), 4 byte dài, thân
const khung = (loai, than) => { const h = Buffer.alloc(5); h[0] = loai; h.writeUInt32BE(than.length, 1); return Buffer.concat([h, than]); };
function docKhung(nhan) {
	let du = Buffer.alloc(0);
	return (b) => {
		du = Buffer.concat([du, b]);
		while (du.length >= 5 && du.length >= 5 + du.readUInt32BE(1)) { const n = du.readUInt32BE(1); nhan(du[0], du.subarray(5, 5 + n)); du = du.subarray(5 + n); }
	};
}
const soat = () => { let n = 0; const o = { sai: 0, get n() { return n; }, them(b) { for (const x of b) if (x !== byteThu(n++)) o.sai++; } }; return o; };

const goiW = (d) => fetch(`http://127.0.0.1:${WR}/${d}`).then((r) => r.text()).catch(() => "");

async function ca(ten, pha, { tocDo = Infinity, sau = null, duong = "", dai: DAI = 75 } = {}) {
	const kq = { ten, khung: 0, lyDo: "", ngat: null, svDong: null, wsMo: 0 };
	const len = soat(), xuong = soat();
	let sv;
	const congGame = await nghe((s) => {
		const dau = !sv; // chỉ tính kết nối của người chơi: Worker mở thêm một kết nối trắng thì không được tưởng là họ
		sv ??= s; s.setNoDelay(true);
		let gui = 0, choTra = false, hoi = Date.now();
		s.on("error", () => {});
		s.on("data", docKhung((l, b) => { if (l === 1) choTra = false; else len.them(b); }));
		const t = setInterval(() => {
			s.write(khung(0, mau(gui, 7000))); gui += 7000;
			const cho = Date.now() - hoi;
			if (choTra && cho >= HAN * 1000) { kq.ngat ??= giay(); kq.lyDo ||= "server da: Timed out"; s.end(khung(2, Buffer.from("Timed out"))); clearInterval(t); }
			else if (!choTra && cho >= 15000) { choTra = true; hoi = Date.now(); s.write(khung(1, Buffer.alloc(8))); }
		}, 50);
		s.on("close", () => { clearInterval(t); if (dau) kq.svDong = giay(); });
		s.da = (chu) => { clearInterval(t); s.end(khung(2, Buffer.from(chu))); };
	});
	// proxy phá mạng: `im` = nuốt hết mà không đóng (mạng khựng), chỉ các kết nối cũ hoặc tất cả
	const ds = new Set(), mang = { imHet: false, tat: false };
	const congProxy = await nghe((a) => {
		if (mang.tat) return a.resetAndDestroy(); // không có mạng: mở kết nối mới là hỏng ngay
		const b = net.connect(Number(WR), "127.0.0.1"), n = { a, b, im: false }; ds.add(n); kq.wsMo++;
		const chuyen = (x, y) => {
			let han = 0;
			x.on("data", async (d) => {
				x.pause();
				while ((n.im || mang.imHet) && !x.destroyed) await doi(50);
				if (tocDo < Infinity) { const nay = Date.now(); han = Math.max(han, nay) + d.length / tocDo * 1000; await doi(han - nay); }
				if (!y.destroyed) y.write(d);
				x.resume();
			});
			x.on("error", () => {}); x.on("close", async () => { while ((n.im || mang.imHet) && !n.bo) await doi(50); ds.delete(n); y.destroy(); });
		};
		a.setNoDelay(true); b.setNoDelay(true); chuyen(a, b); chuyen(b, a);
	});
	const cong = await new Promise((r) => { const s = net.createServer(); s.listen(0, "127.0.0.1", () => { const p = s.address().port; s.close(() => r(p)); }); });
	const java = spawn(JAVA, ["-Xmx96m", "-XX:+UseSerialGC", `-Dduongham.port=${cong}`, `-Dduongham.url=ws://127.0.0.1:${congProxy}/${duong}${congGame}`, "-cp", LOP, "duongham.Tunnel"], { stdio: ["ignore", "pipe", "inherit"] });
	let ra = ""; java.stdout.on("data", (d) => { ra += d; });
	while (!ra.includes("Optional")) await doi(50);
	const cl = net.connect(cong, "127.0.0.1"); cl.setNoDelay(true);
	let lan = Date.now(), dut = false, dai = 0;
	cl.on("error", () => {});
	cl.on("data", docKhung((l, b) => {
		const im = Date.now() - lan; if (im > dai) dai = im; lan = Date.now();
		if (l === 0) xuong.them(b); else if (l === 1) cl.write(khung(1, b)); else kq.lyDo = "client doc duoc loi da: " + b;
	}));
	cl.on("close", () => { dut = true; kq.ngat ??= giay(); kq.lyDo ||= "duong ham dong"; });
	let up = 0;
	const t = setInterval(() => {
		if (dut) return clearInterval(t);
		cl.write(khung(0, mau(up, 300))); up += 300;
		if (Date.now() - lan > DOC * 1000) { kq.lyDo ||= "client tu bo: Timed out"; cl.destroy(); }
	}, 50);
	await doi(6000);
	const luc = giay();
	await pha({ ds, mang, cl, java, da: (c) => sv.da(c), quen: () => goiW(`quen/${congGame}`), tat: () => goiW(`tat/${congGame}`), khungCu: () => { for (const n of ds) n.im = true; }, giu: doi });
	while (giay() - luc < DAI - 8 && !(dut && kq.svDong)) await doi(100);
	clearInterval(t);
	await doi(1500);
	Object.assign(kq, { luc, dai: dai / 1000, saiXuong: xuong.sai, saiLen: len.sai, xuong: xuong.n, len: len.n, noiLai: (ra.match(/noi lai lan/g) ?? []).length, dut });
	const chot = { ...kq }; // dọn bàn thử cũng làm server đóng, đừng ghi vào kết quả
	for (const n of ds) { n.bo = n.im = false; n.a.destroy(); n.b.destroy(); }
	mang.imHet = false; cl.destroy(); java.kill();
	return { kq: chot, dat: sau ? sau(chot) : !chot.dut && !chot.svDong && !chot.saiXuong && !chot.saiLen };
}

const kin = (k) => !k.saiXuong && !k.saiLen;
const CA = [
	["binh thuong", async () => {}],
	["mot ket noi kep han, mang van tot", async (x) => x.khungCu()],
	["mang mat 20 giay", async (x) => { x.mang.imHet = true; await x.giu(20000); x.mang.imHet = false; }],
	["mang mat 40 giay", async (x) => { x.mang.imHet = true; await x.giu(40000); x.mang.imHet = false; }],
	["ket noi bi cat ngang (RST) ba lan", async (x) => { for (let i = 0; i < 3; i++) { for (const n of x.ds) n.a.resetAndDestroy(); await x.giu(5000); } }],
	["duong hep 100 KB/giay", async () => {}, { tocDo: 100_000 }],
	["nguoi choi thoat", async (x) => x.cl.end(), { sau: (k) => kin(k) && k.svDong - k.luc < 2 }],
	["nguoi choi thoat luc ket noi dang kep", async (x) => { x.khungCu(); await x.giu(500); x.cl.end(); }, { sau: (k) => !k.saiLen && k.svDong && k.svDong - k.luc < 6 }],
	["mat mang roi thoat, 8 giay sau co lai", async (x) => { x.khungCu(); x.mang.tat = true; await x.giu(300); x.cl.end(); await x.giu(8000); x.mang.tat = false; }, { sau: (k) => !k.saiLen && k.svDong && k.svDong - k.luc < 20 }],
	["thoat ngay luc mang vua mat", async (x) => { x.khungCu(); x.cl.end(); }, { sau: (k) => !k.saiLen && k.svDong && k.svDong - k.luc < 12 }],
	["mod moi gap Worker cu, ket noi kep", async (x) => x.khungCu(), { duong: "workercu/", sau: (k) => k.dut && k.ngat - k.luc > 25 && k.ngat - k.luc < 36 }],
	["tat o noiLai luc dang choi roi ket noi kep", async (x) => { await x.tat(); x.khungCu(); }],
	["tat o noiLai, thoat luc ket noi dang kep", async (x) => { await x.tat(); x.khungCu(); await x.giu(500); x.cl.end(); }, { sau: (k) => !k.saiLen && k.svDong && k.svDong - k.luc < 6 }],
	["server da nguoi choi", async (x) => x.da("Bi da"), { sau: (k) => kin(k) && k.lyDo.endsWith("Bi da") }],
	["server da luc ket noi dang kep", async (x) => { x.khungCu(); await x.giu(500); x.da("Bi da"); }, { sau: (k) => kin(k) && k.lyDo.endsWith("Bi da") }],
	["mod moi gap Worker cu", async () => {}, { duong: "workercu/" }],
	["Worker khoi dong lai, mat phien", async (x) => { await x.quen(); for (const n of x.ds) n.a.resetAndDestroy(); }, { sau: (k) => kin(k) && k.dut && k.ngat - k.luc < 5 }],
	["may nguoi choi sap", async (x) => x.java.kill("SIGKILL"), { sau: (k) => k.svDong && k.svDong - k.luc < 35 }],
	["may nguoi choi mat dien, WebSocket khong dong", async (x) => { x.khungCu(); x.java.kill("SIGKILL"); }, { sau: (k) => k.svDong && k.svDong - k.luc < 95, dai: 100 }],
];

// Lời chào của Worker lúc server chưa sẵn sàng (greet), bằng gói Minecraft thật: xem danh sách server, và bấm vào chơi rồi đợi server lên.
async function chao() {
	const nhanDuoc = [];
	const cong = await nghe((s) => { s.on("error", () => {}); s.on("data", (b) => { nhanDuoc.push(b); s.write("CHAO TU GAME"); }); });
	const goi = (id, ...than) => { const b = Buffer.concat([Buffer.from([id]), ...than]); return Buffer.concat([Buffer.from([b.length]), b]); };
	const bat = (kieu) => goi(0, Buffer.from([0x81, 0x02, 4]), Buffer.from("thu."), Buffer.from([0x63, 0xdd, kieu]));
	const mo = async () => {
		const w = new WebSocket(`ws://127.0.0.1:${WR}/workercu/${cong}?goi=du`), nhan = [];
		w.binaryType = "arraybuffer"; w.onmessage = (e) => nhan.push(Buffer.from(e.data)); w.onerror = () => {};
		await new Promise((r, x) => { w.onopen = r; w.onclose = x; });
		return { w, chu: () => Buffer.concat(nhan).toString("latin1") };
	};
	await goiW(`ngu/${cong}/0`);
	const xem = await mo(), hoi = Buffer.from("12345678");
	xem.w.send(Buffer.concat([bat(1), goi(0)])); await doi(300); xem.w.send(goi(1, hoi)); await doi(1500);
	const a = xem.chu().includes('"protocol":257') && xem.chu().endsWith("\x0112345678") && !nhanDuoc.length;
	const vao = await mo(), dau = Buffer.concat([bat(2), goi(0, Buffer.from([3]), Buffer.from("Thu"), Buffer.alloc(16))]);
	vao.w.send(dau); await doi(4000);
	const b = vao.chu().includes("duongham:cho") && !nhanDuoc.length;
	await goiW(`ngu/${cong}/1`); await doi(4500);
	const c = Buffer.concat(nhanDuoc).equals(dau) && vao.chu().endsWith("CHAO TU GAME");
	vao.w.close();
	return [["chao: xem danh sach luc server chua san sang", a], ["chao: bam vao choi thi duoc giu lai doi server", b], ["chao: server len thi game nhan dung goi dang nhap, khong thua khong thieu", c]];
}
const [kq, loiChao] = await Promise.all([Promise.all(CA.filter((c) => c[0].includes(LOC)).map(([t, p, o]) => ca(t, p, o))), "chao".includes(LOC) ? chao() : []]);
for (const [t, dat] of loiChao) { console.log(`${dat ? "DAT " : "HONG"} ${t}`); kq.push({ dat }); }
for (const { kq: k, dat } of kq) if (k) console.log(`${dat ? "DAT " : "HONG"} ${k.ten} | con noi: ${!k.dut}${k.dut ? `, dut sau ${(k.ngat - k.luc).toFixed(1)} giay (${k.lyDo})` : ""} | khung dai nhat ${k.dai.toFixed(1)} giay | noi lai ${k.noiLai} | byte xuong ${k.xuong} len ${k.len}, sai ${k.saiXuong}/${k.saiLen} | server dong sau ${k.svDong ? (k.svDong - k.luc).toFixed(1) : "-"}`);
console.log(`KET QUA ${KIEU}: ${kq.filter((x) => x.dat).length}/${kq.length} dat`);
process.exit(kq.length && kq.every((x) => x.dat) ? 0 : 1);
