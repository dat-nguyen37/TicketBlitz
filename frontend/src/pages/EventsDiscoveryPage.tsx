import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Calendar,
  MapPin,
  Search,
  Sparkles,
  SlidersHorizontal,
  Ticket,
  ArrowUpRight,
} from 'lucide-react';
import { Pagination } from '../components/Pagination';
import { apiRequest } from '../lib/apiClient';
import { CATEGORY_LABELS, formatShortDate, formatVnd, STATUS_LABELS } from '../lib/format';
import type { EventCategory, EventStatus, EventSummary, PageResponse } from '../types/api';

const CATEGORIES: Array<EventCategory | ''> = [
  '',
  'CONCERT',
  'FESTIVAL',
  'CONFERENCE',
  'ESPORTS',
  'THEATER',
  'COMEDY',
];

export function EventsDiscoveryPage() {
  const [search, setSearch] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [category, setCategory] = useState<EventCategory | ''>('');
  const [status, setStatus] = useState<EventStatus | ''>('');
  const [sort, setSort] = useState('startTime,asc');
  const [page, setPage] = useState(0);

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['events', category, status, debouncedSearch, page, sort],
    queryFn: () => {
      const params = new URLSearchParams();
      params.set('page', String(page));
      params.set('size', '9');
      params.set('sort', sort);
      if (category) params.set('category', category);
      if (status) params.set('status', status);
      if (debouncedSearch.trim()) params.set('search', debouncedSearch.trim());
      return apiRequest<PageResponse<EventSummary>>(`/api/events?${params.toString()}`);
    },
    placeholderData: (prev) => prev,
  });

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setDebouncedSearch(search);
  };

  return (
    <div>
      {/* Hero Banner */}
      <section className="relative overflow-hidden border-b border-zinc-900 bg-gradient-to-b from-violet-950/40 via-zinc-950 to-zinc-950">
        <div className="pointer-events-none absolute -top-24 left-1/2 h-96 w-[44rem] -translate-x-1/2 rounded-full bg-violet-600/20 blur-3xl" />
        <div className="mx-auto max-w-7xl px-4 py-14 sm:px-6 sm:py-20 lg:px-8 relative">
          <div className="mx-auto max-w-3xl text-center">
            <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-violet-500/30 bg-violet-500/10 px-3.5 py-1 text-xs font-medium text-violet-300">
              <Sparkles className="h-3.5 w-3.5" />
              Sơ đồ ghế thời gian thực • Giữ chỗ tức thì không trùng lặp
            </div>
            <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight text-white leading-tight">
              Săn vé sự kiện đỉnh cao{' '}
              <span className="bg-gradient-to-r from-violet-400 via-fuchsia-400 to-amber-300 bg-clip-text text-transparent">
                trong tích tắc
              </span>
            </h1>
            <p className="mt-4 text-sm sm:text-base text-zinc-400 leading-relaxed">
              Khám phá concert, lễ hội âm nhạc, giải đấu Esports và hội nghị hàng đầu. Chọn vị trí
              đẹp nhất trực tiếp trên sơ đồ ghế sống động và nhận vé QR tức thì.
            </p>

            <form onSubmit={handleSearchSubmit} className="mt-8 flex flex-col sm:flex-row gap-2.5">
              <div className="relative flex-1">
                <Search className="absolute left-4 top-3.5 h-5 w-5 text-zinc-500" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Tìm tên sự kiện, nghệ sĩ, địa điểm hoặc thành phố..."
                  className="w-full rounded-2xl border border-zinc-800 bg-zinc-900/90 py-3.5 pl-12 pr-4 text-sm text-white placeholder-zinc-500 shadow-xl focus:border-violet-500 focus:outline-none"
                />
              </div>
              <button
                type="submit"
                className="rounded-2xl bg-gradient-to-r from-violet-600 to-fuchsia-600 px-7 py-3.5 text-sm font-semibold text-white shadow-lg shadow-violet-600/25 hover:brightness-110 transition-all"
              >
                Tìm kiếm
              </button>
            </form>
          </div>
        </div>
      </section>

      {/* Filters & Event Grid */}
      <section className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4 mb-8">
          <div className="flex flex-wrap items-center gap-2">
            {CATEGORIES.map((cat) => {
              const active = category === cat;
              return (
                <button
                  key={cat || 'ALL'}
                  type="button"
                  onClick={() => {
                    setCategory(cat);
                    setPage(0);
                  }}
                  className={`rounded-full px-4 py-1.5 text-xs font-semibold transition-all ${
                    active
                      ? 'bg-violet-600 text-white shadow-md shadow-violet-600/30'
                      : 'border border-zinc-800 bg-zinc-900/70 text-zinc-400 hover:border-zinc-700 hover:text-zinc-200'
                  }`}
                >
                  {cat ? CATEGORY_LABELS[cat] : 'Tất cả'}
                </button>
              );
            })}
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <div className="inline-flex items-center gap-2 rounded-xl border border-zinc-800 bg-zinc-900/80 px-3 py-1.5">
              <SlidersHorizontal className="h-3.5 w-3.5 text-zinc-400" />
              <select
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as EventStatus | '');
                  setPage(0);
                }}
                className="bg-transparent text-xs font-medium text-zinc-200 focus:outline-none"
              >
                <option value="" className="bg-zinc-900">
                  Mọi trạng thái
                </option>
                <option value="PUBLISHED" className="bg-zinc-900">
                  Đang mở bán
                </option>
                <option value="UPCOMING" className="bg-zinc-900">
                  Sắp mở bán
                </option>
                <option value="SOLD_OUT" className="bg-zinc-900">
                  Hết vé
                </option>
              </select>
            </div>

            <select
              value={sort}
              onChange={(e) => {
                setSort(e.target.value);
                setPage(0);
              }}
              className="rounded-xl border border-zinc-800 bg-zinc-900/80 px-3 py-1.5 text-xs font-medium text-zinc-200 focus:border-violet-500 focus:outline-none"
            >
              <option value="startTime,asc" className="bg-zinc-900">
                Sắp diễn ra nhất
              </option>
              <option value="minPrice,asc" className="bg-zinc-900">
                Giá thấp đến cao
              </option>
              <option value="minPrice,desc" className="bg-zinc-900">
                Giá cao đến thấp
              </option>
            </select>
          </div>
        </div>

        {isLoading && !data ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {Array.from({ length: 6 }).map((_, idx) => (
              <div
                key={idx}
                className="h-96 animate-pulse rounded-2xl border border-zinc-800/80 bg-zinc-900/60"
              />
            ))}
          </div>
        ) : isError ? (
          <div className="rounded-2xl border border-rose-500/30 bg-rose-500/10 p-8 text-center">
            <p className="text-sm font-semibold text-rose-200">
              Không thể tải danh sách sự kiện
            </p>
            <p className="mt-1 text-xs text-rose-300/80">
              {error instanceof Error ? error.message : 'Vui lòng kiểm tra kết nối máy chủ.'}
            </p>
          </div>
        ) : !data?.items?.length ? (
          <div className="rounded-2xl border border-zinc-800 bg-zinc-900/50 p-14 text-center">
            <Ticket className="mx-auto h-10 w-10 text-zinc-600" />
            <p className="mt-3 text-base font-semibold text-zinc-200">
              Không tìm thấy sự kiện phù hợp
            </p>
            <p className="mt-1 text-xs text-zinc-500">
              Thử đổi từ khóa tìm kiếm hoặc chọn danh mục khác.
            </p>
          </div>
        ) : (
          <>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
              {data.items.map((event) => {
                const isSoldOut = event.status === 'SOLD_OUT' || event.availableSeats === 0;
                return (
                  <Link
                    key={event.id}
                    to={`/events/${event.id}`}
                    className="group flex flex-col overflow-hidden rounded-2xl border border-zinc-800/80 bg-zinc-900/60 hover:border-violet-500/50 hover:bg-zinc-900 transition-all duration-300 shadow-lg hover:shadow-violet-950/30"
                  >
                    <div className="relative h-48 overflow-hidden bg-zinc-950">
                      <img
                        src={event.bannerUrl}
                        alt={event.title}
                        className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
                        loading="lazy"
                      />
                      <div className="absolute inset-0 bg-gradient-to-t from-zinc-950 via-zinc-950/20 to-transparent" />
                      <div className="absolute left-3 top-3 flex items-center gap-2">
                        <span className="rounded-full bg-zinc-950/80 backdrop-blur-md px-2.5 py-1 text-[11px] font-semibold text-violet-300 border border-violet-500/30">
                          {CATEGORY_LABELS[event.category]}
                        </span>
                        <span
                          className={`rounded-full px-2.5 py-1 text-[11px] font-semibold backdrop-blur-md border ${
                            isSoldOut
                              ? 'bg-zinc-900/85 text-zinc-400 border-zinc-700'
                              : event.status === 'UPCOMING'
                                ? 'bg-amber-500/20 text-amber-300 border-amber-500/30'
                                : 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                          }`}
                        >
                          {STATUS_LABELS[event.status]}
                        </span>
                      </div>
                    </div>

                    <div className="flex flex-1 flex-col p-5">
                      <h2 className="text-base font-bold text-white group-hover:text-violet-300 transition-colors line-clamp-2">
                        {event.title}
                      </h2>

                      <div className="mt-3 space-y-1.5 text-xs text-zinc-400">
                        <div className="flex items-center gap-2">
                          <Calendar className="h-3.5 w-3.5 text-violet-400 shrink-0" />
                          <span>{formatShortDate(event.startTime)}</span>
                        </div>
                        <div className="flex items-center gap-2">
                          <MapPin className="h-3.5 w-3.5 text-fuchsia-400 shrink-0" />
                          <span className="truncate">
                            {event.venue}, {event.city}
                          </span>
                        </div>
                      </div>

                      <div className="mt-auto pt-4 mt-5 flex items-end justify-between border-t border-zinc-800/80">
                        <div>
                          <p className="text-[11px] text-zinc-500">Giá vé từ</p>
                          <p className="text-base font-bold text-white">
                            {formatVnd(event.minPrice)}
                          </p>
                        </div>
                        <div className="text-right">
                          <p className="text-[11px] text-zinc-400">
                            Còn{' '}
                            <span className="font-semibold text-emerald-400">
                              {event.availableSeats}
                            </span>
                            /{event.totalSeats} ghế
                          </p>
                          <span className="mt-0.5 inline-flex items-center gap-1 text-xs font-semibold text-violet-400 group-hover:translate-x-0.5 transition-transform">
                            Chọn ghế
                            <ArrowUpRight className="h-3.5 w-3.5" />
                          </span>
                        </div>
                      </div>
                    </div>
                  </Link>
                );
              })}
            </div>

            <Pagination
              page={data.page}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              onPageChange={(next) => {
                setPage(next);
                window.scrollTo({ top: 0, behavior: 'smooth' });
              }}
            />
          </>
        )}
      </section>
    </div>
  );
}
