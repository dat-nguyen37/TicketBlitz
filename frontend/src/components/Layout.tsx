import { Outlet } from 'react-router-dom';
import { Navbar } from './Navbar';

export function Layout() {
  return (
    <div className="min-h-screen flex flex-col bg-zinc-950 text-zinc-100">
      <Navbar />
      <main className="flex-1">
        <Outlet />
      </main>
      <footer className="border-t border-zinc-900 bg-zinc-950/90 py-8 mt-16">
        <div className="mx-auto flex max-w-7xl flex-col sm:flex-row items-center justify-between gap-4 px-4 sm:px-6 lg:px-8 text-xs text-zinc-500">
          <p>© {new Date().getFullYear()} TicketBlitz. Nền tảng đặt vé sự kiện thời gian thực.</p>
          <p>Thanh toán bảo mật VietQR SePay &amp; Ví nội bộ • Vé điện tử QR chuẩn HMAC-SHA256</p>
        </div>
      </footer>
    </div>
  );
}
