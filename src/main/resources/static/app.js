const state = {
    user: null,
    events: [],
    activeCategory: "ALL",
    searchQuery: "",
    popularOnly: false,
    currentEvent: null,
    selectedTierName: null,
    currentAnalysis: null,
    authMode: "login",
    suggestedTierName: null,
};

const el = (id) => document.getElementById(id);

async function api(url, options = {}) {
    const res = await fetch(url, {
        headers: { "Content-Type": "application/json", ...(options.headers || {}) },
        ...options,
    });
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
        throw new Error((data && (data.error || data.message)) || `Request failed (${res.status})`);
    }
    return data;
}

function showToast(msg) {
    const toast = el("toast");
    toast.textContent = msg;
    toast.classList.remove("hidden");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toast.classList.add("hidden"), 3200);
}

function escapeHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;");
}

/* ==================== AUTH ==================== */

async function loadSession() {
    try {
        state.user = await api("/api/auth/me");
    } catch {
        state.user = null;
    }
    renderAuthBar();
}

function renderAuthBar() {
    const bar = el("auth-bar");
    const orgNav = el("nav-organizer");

    if (state.user) {
        const roleLabel = state.user.role === "ADMIN" ? "Organizer" : "Attendee";
        bar.innerHTML = `
            <div class="user-chip">
                <span><strong>${escapeHtml(state.user.name)}</strong> <small class="pill pill-neutral">${roleLabel}</small></span>
                <button type="button" class="btn btn-xs btn-secondary" id="btn-logout">Sign out</button>
            </div>
        `;
        el("btn-logout").addEventListener("click", logout);
        orgNav.classList.toggle("hidden", state.user.role !== "ADMIN");
    } else {
        bar.innerHTML = `
            <button type="button" class="btn btn-ghost" id="btn-open-login">Sign in</button>
            <button type="button" class="btn btn-primary" id="btn-open-signup">Create account</button>
        `;
        el("btn-open-login").addEventListener("click", () => openAuthDialog("login"));
        el("btn-open-signup").addEventListener("click", () => openAuthDialog("signup"));
        orgNav.classList.add("hidden");
    }
}

function openAuthDialog(mode) {
    state.authMode = mode;
    const isSignup = mode === "signup";
    el("auth-dialog-title").textContent = isSignup ? "Create EventSphere Account" : "Sign in to EventSphere";
    el("tab-login").classList.toggle("active", !isSignup);
    el("tab-signup").classList.toggle("active", isSignup);
    el("tab-login").setAttribute("aria-selected", String(!isSignup));
    el("tab-signup").setAttribute("aria-selected", String(isSignup));
    el("field-name").classList.toggle("hidden", !isSignup);
    el("field-role").classList.toggle("hidden", !isSignup);
    el("demo-login-bar").classList.toggle("hidden", isSignup);
    el("auth-submit-btn").textContent = isSignup ? "Create account" : "Sign in";
    el("auth-error").classList.add("hidden");
    el("auth-dialog").showModal();
}

async function handleAuthSubmit(e) {
    e.preventDefault();
    const errEl = el("auth-error");
    errEl.classList.add("hidden");

    const email = el("auth-email").value.trim();
    const password = el("auth-password").value;

    try {
        if (state.authMode === "signup") {
            const name = el("auth-name").value.trim();
            if (!name) throw new Error("Please enter your full name.");
            const role = document.querySelector('input[name="auth-role"]:checked')?.value || "USER";
            state.user = await api("/api/auth/signup", {
                method: "POST",
                body: JSON.stringify({ name, email, password, role }),
            });
            showToast(`Welcome, ${state.user.name}!`);
        } else {
            state.user = await api("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({ email, password }),
            });
            showToast(`Signed in as ${state.user.name}`);
        }
        el("auth-dialog").close();
        renderAuthBar();
    } catch (err) {
        errEl.textContent = err.message;
        errEl.classList.remove("hidden");
    }
}

async function logout() {
    await api("/api/auth/logout", { method: "POST" });
    state.user = null;
    renderAuthBar();
    switchView("discover");
    showToast("Signed out");
}

/* ==================== NAVIGATION ==================== */

function switchView(viewName) {
    document.querySelectorAll(".nav-pill").forEach((btn) => {
        btn.classList.toggle("active", btn.dataset.view === viewName);
    });
    el("view-discover").classList.toggle("hidden", viewName !== "discover");
    el("view-bookings").classList.toggle("hidden", viewName !== "bookings");
    el("view-organizer").classList.toggle("hidden", viewName !== "organizer");

    if (viewName === "bookings") loadBookings();
    if (viewName === "organizer") loadOrganizerEvents();
}

/* ==================== EVENT DISCOVERY ==================== */

async function loadEvents() {
    const params = new URLSearchParams();
    if (state.activeCategory !== "ALL") params.set("category", state.activeCategory);
    if (state.searchQuery) params.set("q", state.searchQuery);
    if (state.popularOnly) params.set("popularOnly", "true");

    state.events = await api(`/api/events?${params.toString()}`);
    renderEventsGrid();
}

function crowdPillClass(level) {
    if (level === "PEAK" || level === "HIGH") return "pill-crimson";
    if (level === "MODERATE") return "pill-amber";
    return "pill-emerald";
}

function minTierPrice(event) {
    if (!event.seatTiers || event.seatTiers.length === 0) return null;
    return Math.min(...event.seatTiers.map((t) => t.price));
}

function renderEventsGrid() {
    const grid = el("events-grid");
    el("stat-total-events").textContent = state.events.length;
    el("stat-bookable-events").textContent = state.events.filter((e) => e.directlyBookable).length;
    el("stat-live-events").textContent = state.events.filter((e) => e.live).length;

    if (state.events.length === 0) {
        grid.innerHTML = `<div class="empty-state">No events matched your filters. Try clearing the search or category filter.</div>`;
        return;
    }

    grid.innerHTML = state.events.map((ev) => {
        const analysis = ev.cachedAnalysis;
        const crowdPct = ev.liveCrowdPercent > 0
            ? ev.liveCrowdPercent
            : (analysis ? analysis.predictedOccupancyPercent : 55);
        const crowdLevel = analysis ? analysis.crowdLevel : "MODERATE";
        const popScore = analysis ? `${analysis.popularityScore}/100` : "--";
        const price = minTierPrice(ev);
        const bookable = ev.directlyBookable;

        return `
            <article class="event-card">
                <div class="card-accent-bar theme-${escapeHtml(ev.accentTheme || "terracotta")}"></div>
                <div class="badge-row">
                    <span class="pill pill-neutral">${escapeHtml(ev.category)}</span>
                    ${ev.live ? `<span class="pill pill-live"><span class="live-dot"></span>LIVE</span>` : ""}
                    ${ev.popularEvent ? `<span class="pill pill-cobalt">Popular</span>` : ""}
                    ${bookable
                        ? `<span class="pill pill-emerald">${ev.totalRemainingSeats} seats left</span>`
                        : `<span class="pill pill-amber">Partner Ticket Link</span>`
                    }
                    <span class="pill ${crowdPillClass(crowdLevel)}">${crowdPct}% · ${escapeHtml(crowdLevel)}</span>
                </div>
                <h3>${escapeHtml(ev.title)}</h3>
                <div class="event-meta">
                    <span>${escapeHtml(ev.venue)} · ${escapeHtml(ev.city)}</span>
                    <span class="mono">${escapeHtml(ev.eventDateTime)}</span>
                </div>
                <div class="metrics-strip">
                    <div class="metric-item">
                        <small>${ev.live ? "Live Crowd" : "Crowd Forecast"}</small>
                        <strong>${crowdPct}% (${escapeHtml(crowdLevel)})</strong>
                    </div>
                    <div class="metric-item">
                        <small>Popularity</small>
                        <strong>${escapeHtml(popScore)}</strong>
                    </div>
                </div>
                <footer>
                    <span class="price-tag">${bookable && price !== null ? `From ₹${price}` : "External Link + Analysis"}</span>
                    <button type="button" class="btn btn-primary btn-sm" data-open-event="${escapeHtml(ev.id)}">
                        ${bookable ? "Book &amp; Analyze" : "View Crowd Analysis"}
                    </button>
                </footer>
            </article>
        `;
    }).join("");

    grid.querySelectorAll("[data-open-event]").forEach((btn) => {
        btn.addEventListener("click", () => openEventWorkspace(btn.dataset.openEvent));
    });
}

/* ==================== EVENT WORKSPACE MODAL ==================== */

async function openEventWorkspace(eventId) {
    const ev = await api(`/api/events/${eventId}`);
    state.currentEvent = ev;
    state.suggestedTierName = null;
    el("booking-error").classList.add("hidden");
    el("booking-success").classList.add("hidden");

    el("event-dialog-title").textContent = ev.title;
    el("modal-subtitle").textContent = `${ev.venue}, ${ev.city} · ${ev.eventDateTime}`;
    el("modal-description").textContent = ev.description || "Curated live event with crowd and seating analysis.";
    el("modal-badges").innerHTML = `
        <span class="pill pill-neutral">${escapeHtml(ev.category)}</span>
        ${ev.live ? `<span class="pill pill-live"><span class="live-dot"></span>LIVE NOW</span>` : ""}
        ${ev.popularEvent ? `<span class="pill pill-cobalt">Popular Event</span>` : ""}
        <span class="pill ${ev.directlyBookable ? "pill-emerald" : "pill-amber"}">
            ${ev.directlyBookable ? "Direct Booking Open" : "External Partner Ticketing"}
        </span>
    `;

    renderBookingPane(ev);
    el("event-dialog").showModal();

    const analysis = await api(`/api/events/${ev.id}/analysis`);
    state.currentAnalysis = analysis;
    state.suggestedTierName = analysis.recommendedTier;
    renderBookingPane(ev);
    renderAnalysisPanels(analysis);
}

function renderBookingPane(ev) {
    const directPane = el("direct-booking-pane");
    const extPane = el("external-booking-pane");

    if (!ev.directlyBookable) {
        directPane.classList.add("hidden");
        extPane.classList.remove("hidden");
        el("external-booking-link").href = ev.externalBookingUrl || "https://in.bookmyshow.com";
        return;
    }

    directPane.classList.remove("hidden");
    extPane.classList.add("hidden");

    const tiers = ev.seatTiers || [];
    if (!state.selectedTierName || !tiers.some((t) => t.name === state.selectedTierName && t.remainingSeats > 0)) {
        const firstOpen = tiers.find((t) => t.remainingSeats > 0);
        state.selectedTierName = firstOpen ? firstOpen.name : (tiers[0]?.name || null);
    }

    el("tier-selector").innerHTML = tiers.map((tier) => {
        const isSelected = tier.name === state.selectedTierName;
        const isSuggested = state.suggestedTierName && tier.name.toLowerCase() === state.suggestedTierName.toLowerCase();
        const disabled = tier.remainingSeats <= 0;
        return `
            <button type="button" class="tier-card ${isSelected ? "selected" : ""} ${isSuggested ? "suggested" : ""}"
                data-tier="${escapeHtml(tier.name)}" ${disabled ? "disabled" : ""}>
                <div class="tier-top">
                    <span>${escapeHtml(tier.name)} ${isSuggested ? '<span class="pill pill-emerald">Suggested</span>' : ""}</span>
                    <span class="mono">₹${tier.price}</span>
                </div>
                <div class="tier-sub">
                    ${tier.remainingSeats} of ${tier.totalSeats} open · ${escapeHtml(tier.crowdTendency || "MODERATE")} crowd · ${escapeHtml(tier.zoneDescription || "")}
                </div>
            </button>
        `;
    }).join("");

    el("tier-selector").querySelectorAll(".tier-card").forEach((card) => {
        card.addEventListener("click", () => {
            state.selectedTierName = card.dataset.tier;
            renderBookingPane(state.currentEvent);
        });
    });

    updateBookingTotal();
}

function updateBookingTotal() {
    const ev = state.currentEvent;
    if (!ev || !ev.seatTiers) return;
    const tier = ev.seatTiers.find((t) => t.name === state.selectedTierName);
    const qty = Number(el("booking-qty").value || 1);
    const subtotal = tier ? tier.price * qty : 0;
    const platformPercent = Number(ev.platformFeePercent ?? 5);
    const gstPercent = Number(ev.gstPercent ?? 18);
    const platformFee = subtotal * platformPercent / 100;
    const gstAmount = platformFee * gstPercent / 100;
    const total = subtotal + platformFee + gstAmount;

    el("booking-subtotal").textContent = `₹${subtotal.toFixed(2)}`;
    el("booking-platform-fee").textContent = `₹${platformFee.toFixed(2)}`;
    el("booking-gst").textContent = `₹${gstAmount.toFixed(2)}`;
    el("booking-platform-label").textContent = `Website fee (${platformPercent}%)`;
    el("booking-gst-label").textContent = `GST on fee (${gstPercent}%)`;
    el("booking-total").textContent = `₹${total.toFixed(2)}`;
}

async function confirmBooking() {
    const errEl = el("booking-error");
    const okEl = el("booking-success");
    errEl.classList.add("hidden");
    okEl.classList.add("hidden");

    if (!state.user) {
        el("event-dialog").close();
        openAuthDialog("login");
        showToast("Please sign in to book tickets.");
        return;
    }

    try {
        const booking = await api("/api/bookings", {
            method: "POST",
            body: JSON.stringify({
                eventId: state.currentEvent.id,
                seatTier: state.selectedTierName,
                quantity: Number(el("booking-qty").value),
            }),
        });
        okEl.textContent = `Confirmed! Pass ${booking.bookingCode} · Seats: ${booking.seatNumbers.join(", ")}`;
        okEl.classList.remove("hidden");
        showToast(`Booked ${booking.quantity} ticket(s) — ${booking.bookingCode}`);
        state.currentEvent = await api(`/api/events/${state.currentEvent.id}`);
        renderBookingPane(state.currentEvent);
        loadEvents();
    } catch (err) {
        errEl.textContent = err.message;
        errEl.classList.remove("hidden");
    }
}

/* ==================== NORMAL CROWD & SEAT ANALYSIS ==================== */

async function runCustomAnalysis() {
    if (!state.currentEvent) return;
    const loader = el("analysis-loading");
    loader.classList.remove("hidden");

    try {
        const analysis = await api(`/api/events/${state.currentEvent.id}/analyze`, {
            method: "POST",
            body: JSON.stringify({
                seatPreference: el("pref-seat").value,
                groupSize: Number(el("pref-group").value),
                forceAi: true,
            }),
        });
        state.currentAnalysis = analysis;
        state.suggestedTierName = analysis.recommendedTier;
        renderAnalysisPanels(analysis);
        renderBookingPane(state.currentEvent);
        loadEvents();
    } catch (err) {
        showToast(err.message);
    } finally {
        loader.classList.add("hidden");
    }
}

function renderAnalysisPanels(a) {
    const sourceLabel = a.source === "GEMINI_AI" ? "Gemini AI"
        : a.source === "ORGANIZER_LIVE" ? "Organizer Live" : "Crowd Engine";
    el("analysis-source-badge").textContent = sourceLabel;

    const timelineBars = (a.hourlyTimeline || []).map((pt) => `
        <div class="bar-col" title="${escapeHtml(pt.note)}">
            <span class="bar-val">${pt.densityPercent}%</span>
            <div class="bar-fill" style="height: ${Math.max(10, pt.densityPercent)}%"></div>
            <span class="bar-lbl">${escapeHtml(pt.timeSlot)}</span>
        </div>
    `).join("");

    el("apanel-crowd").innerHTML = `
        <div class="kpi-row">
            <div class="kpi-box">
                <small>${state.currentEvent?.live ? "Live Crowd Density" : "Predicted Crowd"}</small>
                <strong>${a.predictedOccupancyPercent}% (${escapeHtml(a.crowdLevel)})</strong>
            </div>
            <div class="kpi-box">
                <small>Popularity Score</small>
                <strong>${a.popularityScore} / 100</strong>
            </div>
            <div class="kpi-box">
                <small>Demand Trend</small>
                <strong>${escapeHtml(a.demandTrend)}</strong>
            </div>
        </div>
        <div class="info-item">
            <div>
                <h4>Crowd Forecast (${escapeHtml(a.peakArrivalWindow)})</h4>
                <p>${escapeHtml(a.crowdSummary)}</p>
            </div>
        </div>
        <div class="crowd-bars" aria-label="Hourly crowd density timeline">${timelineBars}</div>
        <div class="info-item">
            <div>
                <h4>Popularity &amp; Demand Outlook</h4>
                <p>${escapeHtml(a.sellOutForecast)} · Audience: ${escapeHtml(a.audienceProfile)}</p>
            </div>
        </div>
    `;

    const codesHtml = (a.suggestedSeatCodes || []).map((c) => `<span class="seat-badge">${escapeHtml(c)}</span>`).join("");
    el("apanel-seat").innerHTML = `
        <div class="info-item">
            <div>
                <h4>Recommended Zone: ${escapeHtml(a.recommendedTier)}</h4>
                <p>${escapeHtml(a.seatSuggestionReason)}</p>
            </div>
        </div>
        <div class="info-item">
            <div>
                <h4>Suggested Seat Codes</h4>
                <div class="seat-codes">${codesHtml}</div>
            </div>
            ${state.currentEvent?.directlyBookable
                ? `<button type="button" class="btn btn-sm btn-primary" id="btn-apply-seat">Select This Tier</button>`
                : ""
            }
        </div>
    `;
    const applyBtn = el("btn-apply-seat");
    if (applyBtn) {
        applyBtn.addEventListener("click", () => {
            const match = (state.currentEvent.seatTiers || []).find(
                (t) => t.name.toLowerCase() === (a.recommendedTier || "").toLowerCase()
            );
            if (match) {
                state.selectedTierName = match.name;
                renderBookingPane(state.currentEvent);
                showToast(`Selected ${match.name}`);
            }
        });
    }
}

/* ==================== MY BOOKINGS ==================== */

async function loadBookings() {
    const list = el("bookings-list");
    if (!state.user) {
        list.innerHTML = `<div class="empty-state">Sign in as an attendee or organizer to view your booked passes.</div>`;
        return;
    }
    try {
        const bookings = await api("/api/bookings/my");
        if (bookings.length === 0) {
            list.innerHTML = `<div class="empty-state">No bookings yet. Explore events and reserve your seat!</div>`;
            return;
        }
        list.innerHTML = bookings.map((b) => `
            <div class="row-card">
                <div>
                    <div class="badge-row">
                        <span class="mono pill pill-neutral">${escapeHtml(b.bookingCode)}</span>
                        <span class="pill ${b.status === "CONFIRMED" ? "pill-emerald" : "pill-crimson"}">${escapeHtml(b.status)}</span>
                    </div>
                    <h3 style="margin:0.35rem 0 0.15rem">${escapeHtml(b.eventTitle)}</h3>
                    <div style="font-size:0.84rem;color:var(--ink-muted)">
                        ${escapeHtml(b.venue)}, ${escapeHtml(b.city)} · ${escapeHtml(b.eventDateTime)} · Tier: <strong>${escapeHtml(b.seatTier)}</strong> · Seats: <span class="mono">${escapeHtml((b.seatNumbers || []).join(", "))}</span>
                    </div>
                </div>
                <div style="display:flex;align-items:center;gap:0.8rem">
                    <strong class="mono">₹${b.totalAmount}</strong>
                    ${b.status === "CONFIRMED"
                        ? `<button type="button" class="btn btn-sm btn-secondary" data-cancel-booking="${escapeHtml(b.id)}">Cancel</button>`
                        : ""
                    }
                </div>
            </div>
        `).join("");

        list.querySelectorAll("[data-cancel-booking]").forEach((btn) => {
            btn.addEventListener("click", async () => {
                await api(`/api/bookings/${btn.dataset.cancelBooking}/cancel`, { method: "POST" });
                showToast("Booking cancelled & seats released");
                loadBookings();
                loadEvents();
            });
        });
    } catch (err) {
        list.innerHTML = `<div class="empty-state">${escapeHtml(err.message)}</div>`;
    }
}

/* ==================== ORGANIZER STUDIO + LIVE / % CROWD CONTROLS ==================== */

async function updateOrganizerCrowd(eventId, liveValue, crowdPercent) {
    try {
        await api(`/api/events/${eventId}/crowd`, {
            method: "PUT",
            body: JSON.stringify({
                live: liveValue,
                crowdPercent: crowdPercent,
            }),
        });
        showToast("Updated live status & crowd %");
        await loadOrganizerEvents();
        await loadEvents();
    } catch (err) {
        showToast(err.message);
    }
}

async function loadOrganizerEvents() {
    const list = el("organizer-events-list");
    if (!state.user || state.user.role !== "ADMIN") {
        list.innerHTML = `<div class="empty-state">Organizer Studio is available for Event Organizer (Admin) accounts.</div>`;
        return;
    }
    const mine = await api("/api/events/mine");
    if (mine.length === 0) {
        list.innerHTML = `<div class="empty-state">You haven't published any events yet. Click "+ Add New Event" or "Auto-Add Popular City Events".</div>`;
        return;
    }
    list.innerHTML = mine.map((ev) => {
        const currentPct = ev.liveCrowdPercent > 0
            ? ev.liveCrowdPercent
            : (ev.cachedAnalysis ? ev.cachedAnalysis.predictedOccupancyPercent : 55);
        return `
            <div class="row-card org-event-card">
                <div style="flex:1 1 280px">
                    <div class="badge-row">
                        <span class="pill pill-neutral">${escapeHtml(ev.category)}</span>
                        ${ev.live ? `<span class="pill pill-live"><span class="live-dot"></span>LIVE</span>` : `<span class="pill pill-neutral">Scheduled</span>`}
                        <span class="pill ${ev.directlyBookable ? "pill-emerald" : "pill-amber"}">
                            ${ev.directlyBookable ? `${ev.totalRemainingSeats} open / ${ev.totalBookedSeats} booked` : "External Booking Link"}
                        </span>
                    </div>
                    <h3 style="margin:0.35rem 0 0.15rem">${escapeHtml(ev.title)}</h3>
                    <div style="font-size:0.84rem;color:var(--ink-muted)">
                        ${escapeHtml(ev.venue)}, ${escapeHtml(ev.city)} · <span class="mono">${escapeHtml(ev.eventDateTime)}</span> · Crowd: <strong class="mono">${currentPct}%</strong>
                    </div>
                </div>

                <div class="crowd-control-bar">
                    <button type="button" class="btn btn-xs ${ev.live ? "btn-primary" : "btn-secondary"}"
                        data-toggle-live="${escapeHtml(ev.id)}" data-live-state="${ev.live}">
                        ${ev.live ? "LIVE: ON" : "Go Live"}
                    </button>
                    <button type="button" class="btn btn-xs btn-secondary" data-set-pct="${escapeHtml(ev.id)}" data-pct="25">25%</button>
                    <button type="button" class="btn btn-xs btn-secondary" data-set-pct="${escapeHtml(ev.id)}" data-pct="55">55%</button>
                    <button type="button" class="btn btn-xs btn-secondary" data-set-pct="${escapeHtml(ev.id)}" data-pct="80">80%</button>
                    <button type="button" class="btn btn-xs btn-secondary" data-set-pct="${escapeHtml(ev.id)}" data-pct="95">95%</button>
                    <input type="number" class="pct-input" min="0" max="100" value="${currentPct}" id="pct-input-${escapeHtml(ev.id)}" aria-label="Custom crowd percentage">
                    <button type="button" class="btn btn-xs btn-secondary" data-apply-pct="${escapeHtml(ev.id)}">Set %</button>
                </div>

                <div style="display:flex;gap:0.45rem">
                    <button type="button" class="btn btn-sm btn-secondary" data-org-view="${escapeHtml(ev.id)}">Inspect</button>
                    <button type="button" class="btn btn-sm btn-secondary" data-org-edit="${escapeHtml(ev.id)}">Edit</button>
                    <button type="button" class="btn btn-sm btn-secondary" data-org-del="${escapeHtml(ev.id)}">Delete</button>
                </div>
            </div>
        `;
    }).join("");

    list.querySelectorAll("[data-toggle-live]").forEach((b) =>
        b.addEventListener("click", () => {
            const isLive = b.dataset.liveState === "true";
            updateOrganizerCrowd(b.dataset.toggleLive, !isLive, null);
        })
    );
    list.querySelectorAll("[data-set-pct]").forEach((b) =>
        b.addEventListener("click", () => {
            updateOrganizerCrowd(b.dataset.setPct, null, Number(b.dataset.pct));
        })
    );
    list.querySelectorAll("[data-apply-pct]").forEach((b) =>
        b.addEventListener("click", () => {
            const val = Number(el(`pct-input-${b.dataset.applyPct}`).value);
            updateOrganizerCrowd(b.dataset.applyPct, null, val);
        })
    );
    list.querySelectorAll("[data-org-view]").forEach((b) =>
        b.addEventListener("click", () => openEventWorkspace(b.dataset.orgView))
    );
    list.querySelectorAll("[data-org-edit]").forEach((b) =>
        b.addEventListener("click", () => openEditEventDialog(mine.find((x) => x.id === b.dataset.orgEdit)))
    );
    list.querySelectorAll("[data-org-del]").forEach((b) =>
        b.addEventListener("click", async () => {
            await api(`/api/events/${b.dataset.orgDel}`, { method: "DELETE" });
            showToast("Event removed");
            loadOrganizerEvents();
            loadEvents();
        })
    );
}

function renderTicketPriceEditor(seatTiers) {
    const defaults = [
        { name: "VIP Front", price: 2499 },
        { name: "Club Lounge", price: 1499 },
        { name: "Balcony Quiet", price: 799 },
    ];
    const tiers = seatTiers && seatTiers.length ? seatTiers : defaults;
    el("ev-ticket-prices").innerHTML = tiers.map((tier) => `
        <div class="form-row-2">
            <div class="field">
                <label>Tier</label>
                <input type="text" value="${escapeHtml(tier.name)}" data-tier-name readonly>
            </div>
            <div class="field">
                <label>Ticket Price (₹)</label>
                <input type="number" min="0" step="0.01" value="${Number(tier.price || 0)}" data-tier-price>
            </div>
        </div>
    `).join("");
}

function getEditedSeatTiers() {
    return Array.from(el("ev-ticket-prices").querySelectorAll(".form-row-2")).map((row) => ({
        name: row.querySelector("[data-tier-name]").value,
        price: Number(row.querySelector("[data-tier-price]").value),
    })).filter((tier) => tier.name);
}

function openCreateEventDialog() {
    el("ev-edit-id").value = "";
    el("add-event-title").textContent = "Publish Local Event";
    el("ev-submit-btn").textContent = "Publish Event & Generate Analysis";
    el("add-event-form").reset();
    el("ev-capacity").value = 600;
    el("ev-tickets-available").checked = true;
    el("ev-platform-fee").value = 5;
    el("ev-gst").value = 18;
    renderTicketPriceEditor(null);
    el("ev-external-wrap").classList.add("hidden");
    el("add-event-error").classList.add("hidden");
    el("add-event-dialog").showModal();
}

function openEditEventDialog(ev) {
    if (!ev) return;
    el("ev-edit-id").value = ev.id;
    el("add-event-title").textContent = "Edit Event Details";
    el("ev-submit-btn").textContent = "Save Changes";
    el("ev-title").value = ev.title || "";
    el("ev-category").value = ev.category || "Music";
    el("ev-city").value = ev.city || "";
    el("ev-venue").value = ev.venue || "";
    el("ev-capacity").value = ev.venueCapacity || 600;
    el("ev-start").value = ev.eventDateTime || "";
    el("ev-end").value = ev.endDateTime || "";
    el("ev-desc").value = ev.description || "";
    el("ev-popular").checked = Boolean(ev.popularEvent);
    el("ev-tickets-available").checked = Boolean(ev.ticketsAvailable);
    el("ev-platform-fee").value = ev.platformFeePercent ?? 5;
    el("ev-gst").value = ev.gstPercent ?? 18;
    renderTicketPriceEditor(ev.seatTiers);
}

async function handleAddOrEditEvent(e) {
    e.preventDefault();
    const errEl = el("add-event-error");
    errEl.classList.add("hidden");
    const editId = el("ev-edit-id").value.trim();
    const ticketsAvailable = el("ev-tickets-available").checked;

    const payload = {
        title: el("ev-title").value.trim(),
        category: el("ev-category").value,
        city: el("ev-city").value.trim(),
        venue: el("ev-venue").value.trim(),
        venueCapacity: Number(el("ev-capacity").value),
        eventDateTime: el("ev-start").value.trim(),
        endDateTime: el("ev-end").value.trim(),
        description: el("ev-desc").value.trim(),
        popularEvent: el("ev-popular").checked,
        ticketsAvailable,
        externalBookingUrl: ticketsAvailable ? "" : el("ev-external-url").value.trim(),
        platformFeePercent: Number(el("ev-platform-fee").value || 0),
        gstPercent: Number(el("ev-gst").value || 0),
        seatTiers: ticketsAvailable ? getEditedSeatTiers() : null,
    };

    try {
        if (editId) {
            await api(`/api/events/${editId}`, { method: "PUT", body: JSON.stringify(payload) });
            showToast("Event updated!");
        } else {
            await api("/api/events", { method: "POST", body: JSON.stringify(payload) });
            showToast("Event published with analysis!");
        }
        el("add-event-dialog").close();
        loadOrganizerEvents();
        loadEvents();
    } catch (err) {
        errEl.textContent = err.message;
        errEl.classList.remove("hidden");
    }
}

/* ==================== WIRING ==================== */

document.addEventListener("DOMContentLoaded", async () => {
    document.querySelectorAll("[data-close-dialog]").forEach((btn) => {
        btn.addEventListener("click", () => el(btn.dataset.closeDialog).close());
    });

    document.querySelectorAll(".nav-pill").forEach((btn) => {
        btn.addEventListener("click", () => switchView(btn.dataset.view));
    });

    el("auth-submit-btn").addEventListener("click", handleAuthSubmit);
    el("booking-qty").addEventListener("input", updateBookingTotal);
    el("btn-confirm-booking").addEventListener("click", confirmBooking);
    el("btn-run-analysis").addEventListener("click", runCustomAnalysis);
    el("btn-open-add-event").addEventListener("click", openCreateEventDialog);

    loadSession();
    loadEvents();
    switchView("discover");
});
