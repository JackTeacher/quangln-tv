(function () {
  const filledIcons = new Set(["heart-fill", "play"]);

  const iconPaths = {
    "heart-fill": '<path d="M12 21.1l-1.3-1.2C5.6 15.3 2.5 12.5 2.5 9.1 2.5 6.4 4.6 4.3 7.3 4.3c1.6 0 3.1.7 4.1 2 1-1.3 2.5-2 4.1-2 2.7 0 4.8 2.1 4.8 4.8 0 3.4-3.1 6.2-8.2 10.8L12 21.1z"/>',
    heart: '<path d="M12 20.6l-1-1C6.2 15.1 3.1 12.3 3.1 9 3.1 6.5 5 4.6 7.4 4.6c1.5 0 2.9.7 3.8 1.9l.8 1 .8-1c.9-1.2 2.3-1.9 3.8-1.9 2.4 0 4.3 1.9 4.3 4.4 0 3.3-3.1 6.1-7.9 10.6l-1 1z"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="M16.5 16.5L21 21"/>',
    layers: '<path d="M12 3l9 5-9 5-9-5 9-5z"/><path d="M3 12.5l9 5 9-5"/><path d="M3 16.5l9 5 9-5"/>',
    refresh: '<path d="M20 11a8 8 0 0 0-14.6-4.5"/><path d="M4 4v4.5h4.5"/><path d="M4 13a8 8 0 0 0 14.6 4.5"/><path d="M20 20v-4.5h-4.5"/>',
    share: '<circle cx="18" cy="5" r="2.4"/><circle cx="6" cy="12" r="2.4"/><circle cx="18" cy="19" r="2.4"/><path d="M8.2 10.8l7.6-4.5M8.2 13.2l7.6 4.5"/>',
    play: '<path d="M8 5.2v13.6L19 12z"/>',
    grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
    movie: '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M7 4v16M17 4v16M3 9h4M17 9h4M3 15h4M17 15h4"/>',
    home: '<path d="M3.5 10.5L12 3l8.5 7.5"/><path d="M5.5 9.5V21h13V9.5"/><path d="M10 21v-6h4v6"/>',
    tv: '<rect x="2.5" y="6" width="19" height="13" rx="2.5"/><path d="M8 2.5l4 3.5 4-3.5"/>',
    bolt: '<path d="M13 2L4.5 13H11l-1 9 8.5-11H12l1-9z"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4.5 21a7.5 7.5 0 0 1 15 0"/>',
    "arrow-left": '<path d="M19 12H5M11 6l-6 6 6 6"/>',
    x: '<path d="M6 6l12 12M18 6L6 18"/>'
  };

  function icon(name) {
    const isFilled = filledIcons.has(name);
    const attrs = isFilled
      ? 'fill="currentColor" stroke="none"'
      : 'fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"';
    return `<svg class="ic" viewBox="0 0 24 24" ${attrs}>${iconPaths[name] || ""}</svg>`;
  }

  function titleBlock(line1, line2, opts) {
    const o = opts || {};
    const size = o.size || 43;
    const y1 = (o.y || 452) - 64;
    const y2 = y1 + size + 1;
    return `
      <rect x="0" y="200" width="400" height="356" fill="url(#${o.dimId})"/>
      <text x="200" y="${y1}" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="${size}" font-weight="800" letter-spacing="2.4" fill="#ffffff">${line1}</text>
      <text x="200" y="${y2}" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="${size}" font-weight="800" letter-spacing="2.4" fill="${o.color || "#ffffff"}">${line2}</text>
    `;
  }

  const posterBuilders = {
    ice: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="ice-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#04122b"/><stop offset=".48" stop-color="#0a3f61"/><stop offset="1" stop-color="#0e7490"/>
          </linearGradient>
          <radialGradient id="ice-planet" cx="34%" cy="28%" r="78%">
            <stop offset="0" stop-color="#f0fdff"/><stop offset=".32" stop-color="#99f6ff"/><stop offset=".7" stop-color="#0ea5e9"/><stop offset="1" stop-color="#075985"/>
          </radialGradient>
          <linearGradient id="ice-mtn" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#bae6fd"/><stop offset=".5" stop-color="#0e7490"/><stop offset="1" stop-color="#041a33"/>
          </linearGradient>
          <linearGradient id="ice-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#020617" stop-opacity="0"/><stop offset="1" stop-color="#020617" stop-opacity=".86"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#ice-bg)"/>
        <g fill="#e0f2fe" opacity=".8">
          <circle cx="42" cy="62" r="1.6"/><circle cx="94" cy="30" r="1.2"/><circle cx="150" cy="82" r="1.4"/><circle cx="330" cy="48" r="1.8"/>
          <circle cx="362" cy="116" r="1.3"/><circle cx="62" cy="142" r="1.2"/><circle cx="26" cy="208" r="1.5"/><circle cx="112" cy="190" r="1.1"/>
        </g>
        <circle cx="252" cy="172" r="104" fill="url(#ice-planet)"/>
        <ellipse cx="252" cy="172" rx="168" ry="33" fill="none" stroke="#a5f3fc" stroke-width="9" opacity=".58" transform="rotate(-17 252 172)"/>
        <ellipse cx="252" cy="172" rx="140" ry="24" fill="none" stroke="#ecfeff" stroke-width="2.5" opacity=".45" transform="rotate(-17 252 172)"/>
        <path d="M210 128l22 17 20-13 17 22-29 10-26-10z" fill="#0369a1" opacity=".45"/>
        <path d="M270 210l24-18 18 22-24 8z" fill="#075985" opacity=".45"/>
        <path d="M0 386L78 292l58 58 46-42 72 82 54-58 92 94v130H0z" fill="#0b3b57"/>
        <path d="M0 416L66 328l46 52 42-28 84 88 74-72 88 78v110H0z" fill="url(#ice-mtn)" opacity=".88"/>
        <path d="M0 462l86-62 70 54 64-42 84 70 96-54v128H0z" fill="#041a33"/>
        <path d="M0 482l86-50 40 26 74-42 80 62 120-44v122H0z" fill="#020f21"/>
        ${titleBlock("HÀNH TINH", "BĂNG GIÁ", { dimId: "ice-dim", size: 44, y1: 446, color: "#cffafe" })}
      </svg>`,

    squad: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="sq-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#1a0b2e"/><stop offset=".45" stop-color="#5b1a43"/><stop offset=".76" stop-color="#c2410c"/><stop offset="1" stop-color="#f59e0b"/>
          </linearGradient>
          <radialGradient id="sq-sun" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fff7d6"/><stop offset=".45" stop-color="#fbbf24"/><stop offset="1" stop-color="#ea580c" stop-opacity=".15"/>
          </radialGradient>
          <linearGradient id="sq-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#05030f" stop-opacity="0"/><stop offset="1" stop-color="#05030f" stop-opacity=".9"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#sq-bg)"/>
        <circle cx="278" cy="170" r="128" fill="url(#sq-sun)" opacity=".8"/>
        <circle cx="278" cy="170" r="82" fill="#fde68a" opacity=".88"/>
        <path d="M40 80l90 190-48-8 38 126-118-214 58 12z" fill="#fff7d6" opacity=".9"/>
        <path d="M58 96l68 142-36-4 26 82-78-146 38 8z" fill="#fb7185" opacity=".75"/>
        <g fill="#12081f">
          <rect x="0" y="336" width="54" height="220"/><rect x="60" y="300" width="48" height="256"/>
          <rect x="114" y="352" width="40" height="204"/><rect x="162" y="282" width="58" height="274"/>
          <rect x="226" y="336" width="44" height="220"/><rect x="276" y="308" width="54" height="248"/>
          <rect x="338" y="362" width="62" height="194"/>
        </g>
        <g fill="#fbbf24" opacity=".85">
          <rect x="14" y="360" width="7" height="9"/><rect x="30" y="386" width="7" height="9"/>
          <rect x="72" y="326" width="8" height="10"/><rect x="88" y="360" width="8" height="10"/>
          <rect x="180" y="306" width="8" height="10"/><rect x="200" y="338" width="8" height="10"/>
          <rect x="238" y="360" width="7" height="9"/><rect x="294" y="332" width="8" height="10"/>
          <rect x="314" y="366" width="8" height="10"/><rect x="356" y="388" width="7" height="9"/>
        </g>
        <path d="M0 462h400v94H0z" fill="#080514" opacity=".62"/>
        ${titleBlock("BIỆT ĐỘI", "ÁNH SÁNG", { dimId: "sq-dim", size: 42, y1: 446, color: "#fde68a" })}
      </svg>`,

    dragon: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="dr-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#021a18"/><stop offset=".5" stop-color="#064e3b"/><stop offset="1" stop-color="#0f2d2b"/>
          </linearGradient>
          <radialGradient id="dr-moon" cx="42%" cy="36%" r="66%">
            <stop offset="0" stop-color="#fff7d6"/><stop offset=".45" stop-color="#fcd34d"/><stop offset="1" stop-color="#b45309"/>
          </radialGradient>
          <linearGradient id="dr-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#01110f" stop-opacity="0"/><stop offset="1" stop-color="#01110f" stop-opacity=".9"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#dr-bg)"/>
        <circle cx="270" cy="138" r="92" fill="url(#dr-moon)" opacity=".9"/>
        <circle cx="270" cy="138" r="116" fill="none" stroke="#fbbf24" stroke-width="2" opacity=".28"/>
        <g fill="#fde68a" opacity=".7">
          <circle cx="48" cy="54" r="1.4"/><circle cx="120" cy="36" r="1.1"/><circle cx="356" cy="90" r="1.4"/><circle cx="76" cy="176" r="1.2"/>
        </g>
        <path d="M52 318 C108 236, 188 222, 224 272 C256 318, 310 326, 356 276 C326 356, 248 372, 198 330 C164 302, 118 318, 92 366 Z" fill="none" stroke="#fbbf24" stroke-width="26" stroke-linecap="round" opacity=".86"/>
        <path d="M52 318 C108 236, 188 222, 224 272 C256 318, 310 326, 356 276" fill="none" stroke="#fef3c7" stroke-width="7" stroke-linecap="round" opacity=".7"/>
        <path d="M60 330l-34 26 44-8zM190 228l-16-38 42 24zM308 330l42 22-22 22z" fill="#fbbf24" opacity=".82"/>
        <path d="M0 402l72-58 52 42 44-28 68 62 56-42 108 66v112H0z" fill="#031c19"/>
        <path d="M0 452l100-56 70 48 64-38 86 58 80-32v124H0z" fill="#01110f"/>
        ${titleBlock("TRUYỀN THUYẾT", "RỒNG", { dimId: "dr-dim", size: 38, y1: 442, color: "#fde68a" })}
      </svg>`,

    summer: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="su-bg" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#0e7490"/><stop offset=".36" stop-color="#f59e0b"/><stop offset=".65" stop-color="#fb7185"/><stop offset="1" stop-color="#3b0764"/>
          </linearGradient>
          <radialGradient id="su-sun" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fff7d6"/><stop offset=".55" stop-color="#fde047"/><stop offset="1" stop-color="#fb923c" stop-opacity="0"/>
          </radialGradient>
          <linearGradient id="su-sea" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#fda4af"/><stop offset=".4" stop-color="#0891b2"/><stop offset="1" stop-color="#082f49"/>
          </linearGradient>
          <linearGradient id="su-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#12051f" stop-opacity="0"/><stop offset="1" stop-color="#12051f" stop-opacity=".88"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#su-bg)"/>
        <circle cx="200" cy="196" r="152" fill="url(#su-sun)" opacity=".75"/>
        <circle cx="200" cy="196" r="72" fill="#fff3b0" opacity=".92"/>
        <path d="M0 310h400v246H0z" fill="url(#su-sea)"/>
        <g fill="none" stroke="#bae6fd" stroke-width="5" opacity=".5">
          <path d="M0 346c46-14 82 12 128 0s82 12 128 0 82 12 144 0"/>
          <path d="M0 384c52-14 92 12 144 0s92 12 144 0 72 10 112 0"/>
          <path d="M0 424c46-14 82 10 128 0s82 12 128 0 82 12 144 0"/>
        </g>
        <path d="M0 314c40-26 74-28 110-4 30 20 72 20 104-2 40-28 92-24 122 2 26 22 44 22 64 8v30H0z" fill="#0f172a" opacity=".88"/>
        <path d="M72 320c12-66 22-112 38-150" fill="none" stroke="#0f172a" stroke-width="9" stroke-linecap="round"/>
        <path d="M104 196c-28-8-46-24-54-44M108 178c22-18 46-26 68-24M104 206c-26 10-44 14-66 10" fill="none" stroke="#0f172a" stroke-width="7" stroke-linecap="round"/>
        <rect x="258" y="238" width="58" height="88" rx="5" fill="#1e293b" opacity=".82"/>
        <rect x="274" y="214" width="26" height="30" rx="4" fill="#1e293b" opacity=".82"/>
        <rect x="0" y="286" width="400" height="270" fill="url(#su-dim)" opacity=".7"/>
        ${titleBlock("MÙA HÈ", "1998", { dimId: "su-dim", size: 47, y1: 446, color: "#fde68a" })}
      </svg>`,

    city: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="ci-bg" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#11103a"/><stop offset=".5" stop-color="#312e81"/><stop offset="1" stop-color="#0b1026"/>
          </linearGradient>
          <radialGradient id="ci-moon" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#f5f3ff"/><stop offset=".7" stop-color="#c4b5fd"/><stop offset="1" stop-color="#8b5cf6" stop-opacity=".2"/>
          </radialGradient>
          <linearGradient id="ci-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#050818" stop-opacity="0"/><stop offset="1" stop-color="#050818" stop-opacity=".92"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#ci-bg)"/>
        <circle cx="298" cy="126" r="74" fill="url(#ci-moon)" opacity=".9"/>
        <circle cx="322" cy="108" r="62" fill="#1e1b4b" opacity=".65"/>
        <g fill="#cbd5e1" opacity=".65">
          <circle cx="54" cy="58" r="1.4"/><circle cx="132" cy="44" r="1.2"/><circle cx="192" cy="88" r="1.3"/><circle cx="366" cy="72" r="1.2"/>
        </g>
        <g fill="#0b1026">
          <rect x="0" y="330" width="58" height="226"/><rect x="64" y="268" width="54" height="288"/>
          <rect x="124" y="316" width="44" height="240"/><rect x="174" y="234" width="60" height="322"/>
          <rect x="240" y="292" width="52" height="264"/><rect x="298" y="252" width="46" height="304"/>
          <rect x="350" y="326" width="50" height="230"/>
        </g>
        <g fill="#a5b4fc" opacity=".72">
          <rect x="12" y="354" width="8" height="10"/><rect x="34" y="390" width="8" height="10"/>
          <rect x="78" y="292" width="9" height="11"/><rect x="98" y="330" width="9" height="11"/>
          <rect x="190" y="258" width="9" height="11"/><rect x="214" y="300" width="9" height="11"/>
          <rect x="256" y="318" width="8" height="10"/><rect x="278" y="356" width="8" height="10"/>
          <rect x="310" y="278" width="9" height="11"/><rect x="334" y="322" width="9" height="11"/>
          <rect x="366" y="352" width="8" height="10"/>
        </g>
        <path d="M0 424c62-26 118-18 166 8s114 26 170-8 52-28 64-22v154H0z" fill="#0f172a" opacity=".76"/>
        <path d="M0 470c80-18 140 10 210 12s120-18 190-10v84H0z" fill="#050818" opacity=".86"/>
        ${titleBlock("THÀNH PHỐ", "NGỦ QUÊN", { dimId: "ci-dim", size: 41, y1: 446, color: "#c4b5fd" })}
      </svg>`,

    magic: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="ma-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#1e1148"/><stop offset=".5" stop-color="#4c1d95"/><stop offset="1" stop-color="#1e1b4b"/>
          </linearGradient>
          <radialGradient id="ma-moon" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fff7ed"/><stop offset=".55" stop-color="#fde68a"/><stop offset="1" stop-color="#c084fc" stop-opacity=".15"/>
          </radialGradient>
          <linearGradient id="ma-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#08041a" stop-opacity="0"/><stop offset="1" stop-color="#08041a" stop-opacity=".9"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#ma-bg)"/>
        <circle cx="200" cy="164" r="126" fill="url(#ma-moon)" opacity=".82"/>
        <circle cx="200" cy="164" r="78" fill="#fef3c7" opacity=".9"/>
        <g fill="#e9d5ff" opacity=".8">
          <circle cx="54" cy="72" r="1.7"/><circle cx="118" cy="42" r="1.2"/><circle cx="322" cy="78" r="1.6"/><circle cx="354" cy="156" r="1.2"/>
          <circle cx="66" cy="216" r="1.3"/><circle cx="142" cy="116" r="1.1"/>
        </g>
        <path d="M0 452l58-176 32 54 34-90 42 92 34-64 46 84 40-72 56 172z" fill="#1b1140"/>
        <path d="M126 318V214l16-34 16 34v30l25-52 27 52v106zM236 314v-92l20-40 22 40v88z" fill="#2e1065"/>
        <path d="M136 214l6-16 6 16v28h-12zM254 236l7-18 8 18v24h-15z" fill="#fbbf24" opacity=".88"/>
        <path d="M142 330h64v92h-64zM236 322h60v104h-60z" fill="#1e1148"/>
        <path d="M0 462l84-66 64 42 52-58 70 64 70-44 60 64v92H0z" fill="#0d0725"/>
        <path d="M138 148l100 120M258 138l-90 122" stroke="#fef3c7" stroke-width="2" opacity=".22"/>
        ${titleBlock("HỌC VIỆN", "PHÉP THUẬT", { dimId: "ma-dim", size: 41, y1: 446, color: "#fde68a" })}
      </svg>`,

    island: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="is-bg" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#0f766e"/><stop offset=".45" stop-color="#0891b2"/><stop offset="1" stop-color="#082f49"/>
          </linearGradient>
          <radialGradient id="is-sun" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fff7d6"/><stop offset=".6" stop-color="#fcd34d"/><stop offset="1" stop-color="#fb923c" stop-opacity=".1"/>
          </radialGradient>
          <linearGradient id="is-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#031b26" stop-opacity="0"/><stop offset="1" stop-color="#031b26" stop-opacity=".86"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#is-bg)"/>
        <circle cx="104" cy="132" r="102" fill="url(#is-sun)" opacity=".7"/>
        <circle cx="104" cy="132" r="54" fill="#fef3c7" opacity=".92"/>
        <path d="M0 318h400v238H0z" fill="#0e7490" opacity=".72"/>
        <g fill="none" stroke="#a5f3fc" stroke-width="4" opacity=".5">
          <path d="M0 358c50-16 92 12 146 0s96 12 150 0 76 10 104 0"/>
          <path d="M0 406c42-12 84 12 130 0s96 12 148 0 84 10 122 0"/>
          <path d="M0 456c48-12 86 10 132 0s92 12 144 0 82 10 124 0"/>
        </g>
        <path d="M42 372c44-86 108-124 178-116 58 8 106 48 138 116-96 32-214 34-316 0z" fill="#0f172a"/>
        <path d="M72 364c42-58 88-86 140-86 44 0 80 24 112 86-88 24-166 24-252 0z" fill="#14532d"/>
        <path d="M174 322c6-50 18-84 38-108" fill="none" stroke="#052e16" stroke-width="9" stroke-linecap="round"/>
        <path d="M204 216c-28-4-48-18-60-38M208 198c20-22 44-32 68-32M208 230c-24 10-44 14-66 10" fill="none" stroke="#052e16" stroke-width="7" stroke-linecap="round"/>
        <g fill="none" stroke="#e0f2fe" stroke-width="3" opacity=".8" stroke-linecap="round">
          <path d="M286 154c10-8 20-8 30 0M322 132c8-6 16-6 24 0"/>
        </g>
        <path d="M0 486c94-18 162 8 232 12 62 4 112-8 168-18v76H0z" fill="#031b26" opacity=".7"/>
        ${titleBlock("ĐẢO", "KỲ BÍ", { dimId: "is-dim", size: 45, y1: 452, color: "#a5f3fc" })}
      </svg>`,

    forest: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="fo-bg" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#132a1d"/><stop offset=".5" stop-color="#14532d"/><stop offset="1" stop-color="#052e16"/>
          </linearGradient>
          <radialGradient id="fo-sun" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fef3c7"/><stop offset=".55" stop-color="#f59e0b"/><stop offset="1" stop-color="#b45309" stop-opacity=".05"/>
          </radialGradient>
          <linearGradient id="fo-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#02130a" stop-opacity="0"/><stop offset="1" stop-color="#02130a" stop-opacity=".92"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#fo-bg)"/>
        <circle cx="286" cy="136" r="112" fill="url(#fo-sun)" opacity=".55"/>
        <circle cx="286" cy="136" r="46" fill="#fde68a" opacity=".72"/>
        <g fill="#0a2e1a" opacity=".85">
          <path d="M30 340l34-112 34 112h-18l28 88H20l28-88z"/>
          <path d="M300 356l30-98 30 98h-16l24 78h-76l24-78z"/>
        </g>
        <g fill="#14532d">
          <path d="M96 330l42-142 42 142h-22l34 110H84l34-110z"/>
          <path d="M220 318l38-128 38 128h-20l30 100h-96l30-100z"/>
          <path d="M148 370l28-96 28 96h-14l22 78h-72l22-78z"/>
        </g>
        <g fill="#052e16">
          <path d="M0 414l56-64 48 64h-22l30 82H0z"/>
          <path d="M282 420l54-72 64 72h-24l32 80H260z"/>
          <path d="M164 430l32-52 34 52h-16l22 70h-80l22-70z"/>
        </g>
        <path d="M0 482c60-22 112-14 170 2s122 16 230-6v78H0z" fill="#02130a" opacity=".8"/>
        <path d="M164 392v110M164 448l-24-22M164 438l26-24" stroke="#02130a" stroke-width="7" stroke-linecap="round"/>
        <circle cx="164" cy="386" r="13" fill="#02130a"/>
        ${titleBlock("NGƯỜI", "GÁC RỪNG", { dimId: "fo-dim", size: 43, y1: 450, color: "#fde68a" })}
      </svg>`,

    moon: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="mo-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#070b2a"/><stop offset=".5" stop-color="#1e1b6b"/><stop offset="1" stop-color="#0b1238"/>
          </linearGradient>
          <radialGradient id="mo-moon" cx="38%" cy="32%" r="72%">
            <stop offset="0" stop-color="#ffffff"/><stop offset=".5" stop-color="#c7d2fe"/><stop offset="1" stop-color="#6366f1"/>
          </radialGradient>
          <linearGradient id="mo-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#03051a" stop-opacity="0"/><stop offset="1" stop-color="#03051a" stop-opacity=".92"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#mo-bg)"/>
        <g fill="#e0e7ff" opacity=".85">
          <circle cx="46" cy="64" r="1.7"/><circle cx="106" cy="42" r="1.2"/><circle cx="346" cy="64" r="1.5"/><circle cx="368" cy="158" r="1.2"/>
          <circle cx="66" cy="184" r="1.3"/><circle cx="138" cy="106" r="1.2"/><circle cx="332" cy="232" r="1.2"/>
        </g>
        <circle cx="170" cy="164" r="112" fill="url(#mo-moon)" opacity=".9"/>
        <g fill="#818cf8" opacity=".4">
          <circle cx="132" cy="132" r="18"/><circle cx="206" cy="190" r="26"/><circle cx="148" cy="222" r="12"/><circle cx="218" cy="112" r="10"/>
        </g>
        <path d="M40 356l296-112 20 50-296 112z" fill="#0f172a"/>
        <path d="M40 356l296-112 8 22-296 112z" fill="#38bdf8" opacity=".6"/>
        <g fill="#fde68a">
          <rect x="98" y="334" width="18" height="9" rx="4" transform="rotate(-21 98 334)"/>
          <rect x="144" y="317" width="18" height="9" rx="4" transform="rotate(-21 144 317)"/>
          <rect x="190" y="300" width="18" height="9" rx="4" transform="rotate(-21 190 300)"/>
          <rect x="236" y="283" width="18" height="9" rx="4" transform="rotate(-21 236 283)"/>
          <rect x="282" y="266" width="18" height="9" rx="4" transform="rotate(-21 282 266)"/>
        </g>
        <path d="M0 430l74-42 62 32 50-46 68 50 68-38 78 46v124H0z" fill="#0b1238"/>
        <path d="M0 480c92-18 148 8 220 10 64 2 110-10 180-18v84H0z" fill="#03051a" opacity=".82"/>
        ${titleBlock("TÀU LƯỢN", "MẶT TRĂNG", { dimId: "mo-dim", size: 42, y1: 450, color: "#c7d2fe" })}
      </svg>`,

    wasteland: () => `
      <svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="wa-bg" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#2a1207"/><stop offset=".45" stop-color="#9a3412"/><stop offset=".72" stop-color="#f59e0b"/><stop offset="1" stop-color="#431407"/>
          </linearGradient>
          <radialGradient id="wa-sun" cx="50%" cy="50%" r="50%">
            <stop offset="0" stop-color="#fff7d6"/><stop offset=".5" stop-color="#fbbf24"/><stop offset="1" stop-color="#f97316" stop-opacity="0"/>
          </radialGradient>
          <linearGradient id="wa-dim" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#1a0803" stop-opacity="0"/><stop offset="1" stop-color="#1a0803" stop-opacity=".92"/>
          </linearGradient>
        </defs>
        <rect width="400" height="556" fill="url(#wa-bg)"/>
        <circle cx="210" cy="190" r="136" fill="url(#wa-sun)" opacity=".72"/>
        <circle cx="210" cy="190" r="72" fill="#fef3c7" opacity=".88"/>
        <path d="M0 352c52-28 96-28 150-6 46 18 92 18 138-4 42-20 74-14 112 4v210H0z" fill="#7c2d12"/>
        <path d="M0 394c68-26 122-18 180 6 50 20 106 14 156-8 28-12 46-12 64-4v168H0z" fill="#9a3412"/>
        <path d="M0 438c76-20 142-4 206 14 60 16 122 6 194-12v116H0z" fill="#431407"/>
        <path d="M258 380c18-16 44-16 64 0l10 22h-86z" fill="#1c0a04"/>
        <path d="M268 380l8-30 14 8 12-10 8 32z" fill="#1c0a04"/>
        <path d="M274 394v52M310 394v52" stroke="#1c0a04" stroke-width="8" stroke-linecap="round"/>
        <path d="M0 474c84-22 150 0 230 12 60 8 112 4 170-6v76H0z" fill="#1a0803" opacity=".82"/>
        ${titleBlock("VÙNG ĐẤT", "CUỐI CÙNG", { dimId: "wa-dim", size: 40, y1: 446, color: "#fde68a" })}
      </svg>`
  };

  function posterArt(key) {
    return (posterBuilders[key] || posterBuilders.ice)();
  }

  function heroArt() {
    return `
      <svg viewBox="0 0 430 356" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="hero-bg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#07152c"/><stop offset=".52" stop-color="#0b3d5c"/><stop offset="1" stop-color="#0e7490"/>
          </linearGradient>
          <radialGradient id="hero-planet" cx="34%" cy="28%" r="78%">
            <stop offset="0" stop-color="#f0fdff"/><stop offset=".32" stop-color="#99f6ff"/><stop offset=".7" stop-color="#0ea5e9"/><stop offset="1" stop-color="#075985"/>
          </radialGradient>
          <linearGradient id="hero-mtn" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#bae6fd"/><stop offset=".55" stop-color="#0e7490"/><stop offset="1" stop-color="#041a33"/>
          </linearGradient>
          <linearGradient id="hero-fade" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#020617" stop-opacity="0"/><stop offset=".72" stop-color="#020617" stop-opacity=".35"/><stop offset="1" stop-color="#020617"/>
          </linearGradient>
        </defs>
        <rect width="430" height="356" fill="url(#hero-bg)"/>
        <g fill="#e0f2fe" opacity=".8">
          <circle cx="34" cy="72" r="1.6"/><circle cx="102" cy="42" r="1.2"/><circle cx="164" cy="94" r="1.3"/><circle cx="382" cy="56" r="1.7"/>
          <circle cx="404" cy="138" r="1.2"/><circle cx="56" cy="164" r="1.3"/>
        </g>
        <circle cx="314" cy="154" r="104" fill="url(#hero-planet)"/>
        <ellipse cx="314" cy="154" rx="174" ry="32" fill="none" stroke="#a5f3fc" stroke-width="8" opacity=".55" transform="rotate(-17 314 154)"/>
        <ellipse cx="314" cy="154" rx="146" ry="23" fill="none" stroke="#ecfeff" stroke-width="2.5" opacity=".4" transform="rotate(-17 314 154)"/>
        <path d="M270 112l22 17 20-13 17 22-29 10-26-10z" fill="#0369a1" opacity=".42"/>
        <path d="M0 270L70 208l52 48 40-34 56 58 62-46 150 92v30H0z" fill="#0b3b57"/>
        <path d="M0 286l66-56 42 44 40-26 70 68 68-56 144 76v20H0z" fill="url(#hero-mtn)" opacity=".86"/>
        <path d="M0 312l84-44 62 38 58-34 76 50 150-42v76H0z" fill="#041a33"/>
        <rect width="430" height="356" fill="url(#hero-fade)"/>
      </svg>`;
  }

  function miniArt(key) {
    return `
      <svg viewBox="0 60 400 174" preserveAspectRatio="xMidYMid slice">
        ${posterArt(key).replace('<svg viewBox="0 0 400 556" preserveAspectRatio="xMidYMid slice">', '').replace('</svg>', '')}
      </svg>`;
  }

  document.addEventListener("DOMContentLoaded", function () {
    document.querySelectorAll("[data-icon]").forEach(function (el) {
      el.innerHTML = icon(el.getAttribute("data-icon"));
    });
    document.querySelectorAll("[data-poster]").forEach(function (el) {
      el.innerHTML = posterArt(el.getAttribute("data-poster"));
    });
    document.querySelectorAll("[data-hero]").forEach(function (el) {
      el.innerHTML = heroArt();
    });
    document.querySelectorAll("[data-mini]").forEach(function (el) {
      el.innerHTML = miniArt(el.getAttribute("data-mini"));
    });
  });
})();
