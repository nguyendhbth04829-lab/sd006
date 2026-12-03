/* Simplain design system: cấu hình Tailwind theo DESIGN.md.
   Store (khách hàng) = hướng A Editorial; Ops (/admin, POS) = hướng B Thụy Sĩ.
   Nạp NGAY SAU <script src="https://cdn.tailwindcss.com">. */
(function () {
  var ops = location.pathname.indexOf('/admin') === 0;
  document.documentElement.setAttribute('data-theme', ops ? 'ops' : 'store');

  var N = {50:'#F7F7F5',100:'#EFEFEC',200:'#E2E2DE',300:'#CACAC4',400:'#8A8A84',500:'#6E6E68',600:'#55554F',700:'#3D3D39',800:'#2A2A27',900:'#161615',950:'#0D0D0C'};
  var STORE = {50:'#F2F5F3',100:'#E6ECE8',200:'#C9D6CE',300:'#A3B8AB',400:'#6F8C7A',500:'#4A6655',600:'#2F4A3A',700:'#233A2D',800:'#1B2D23',900:'#14221A',950:'#0C150F'};
  var OPS = {50:'#FFF7ED',100:'#FDEEE6',200:'#FED7AA',300:'#FDBA74',400:'#F97316',500:'#EA580C',600:'#C2410C',700:'#9A3412',800:'#7C2D12',900:'#5C210D',950:'#431407'};
  var RED = {50:'#FEF2F2',100:'#FEE2E2',200:'#FECACA',300:'#FCA5A5',400:'#F87171',500:'#DC2626',600:'#B91C1C',700:'#991B1B',800:'#7F1D1D',900:'#661818',950:'#450A0A'};
  var INFO = {50:'#EFF4FF',100:'#E8EEFC',200:'#C7D7FE',300:'#93B4FD',400:'#608CFA',500:'#3B6CE6',600:'#1D4ED8',700:'#1E40AF',800:'#1E3A8A',900:'#172554',950:'#0F172A'};
  var VIOLET = {50:'#F5F3FF',100:'#EDE9FE',200:'#DDD6FE',300:'#C4B5FD',400:'#A78BFA',500:'#7C3AED',600:'#6D28D9',700:'#5B21B6',800:'#4C1D95',900:'#2E1065',950:'#1E1042'};
  var TEAL = {50:'#F0FDFA',100:'#CCFBF1',200:'#99F6E4',300:'#5EEAD4',400:'#2DD4BF',500:'#0D9488',600:'#0F766E',700:'#115E59',800:'#134E4A',900:'#042F2E',950:'#021F1E'};
  var A = ops ? OPS : STORE;

  var radius = ops
    ? { none:'0', sm:'4px', DEFAULT:'4px', md:'6px', lg:'8px', xl:'8px', '2xl':'12px', '3xl':'12px' }
    : { none:'0', sm:'2px', DEFAULT:'2px', md:'0', lg:'0', xl:'0', '2xl':'0', '3xl':'0' };
  var raised = ops ? '0 1px 2px rgba(22,22,21,.05)' : 'none';
  var overlay = ops ? '0 10px 28px rgba(22,22,21,.12)' : '0 8px 24px rgba(22,22,21,.12)';

  window.tailwind = window.tailwind || {};
  tailwind.config = {
    darkMode: 'class',
    theme: {
      extend: {
        fontFamily: {
          sans: ['"Be Vietnam Pro"', 'system-ui', 'sans-serif'],
          serif: ['Newsreader', 'Georgia', 'serif'],
          display: ['Newsreader', 'Georgia', 'serif'],
          mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace']
        },
        colors: {
          slate: N, gray: N, zinc: N, neutral: N, stone: N,
          blue: A,
          orange: ops ? OPS : A,
          sky: ops ? INFO : A,
          indigo: ops ? INFO : A,
          purple: ops ? VIOLET : A,
          violet: ops ? VIOLET : A,
          fuchsia: ops ? VIOLET : A,
          teal: ops ? TEAL : A,
          cyan: ops ? TEAL : A,
          pink: ops ? RED : A,
          rose: RED, red: RED,
          accent: A, ink: '#161615', paper: '#FFFFFF', sale: '#B42318'
        },
        borderRadius: radius,
        boxShadow: { '2xs': raised, xs: raised, sm: raised, DEFAULT: raised, md: overlay, lg: overlay, xl: overlay, '2xl': overlay }
      }
    }
  };
})();
