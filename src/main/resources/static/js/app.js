const IS_SUBPATH = window.location.pathname.startsWith("/medibot");
const API_BASE = IS_SUBPATH ? "/medibot/api/medibot" : "/api/medibot";
const IS_LOCAL_HOST = ["localhost", "127.0.0.1", "::1"].includes(window.location.hostname);

const state = {
    estado: null,
    dispensadores: [],
    dispensados: [],
    activeView: "all",
    selectedUnitId: null,
    historyFilter: ""
};

const el = {
    sessionBadge: document.getElementById("session-badge"),
    kpiStock: document.getElementById("kpi-stock"),
    kpiCapacidad: document.getElementById("kpi-capacidad"),
    kpiProgress: document.getElementById("kpi-progress"),
    kpiOcupacion: document.getElementById("kpi-ocupacion"),
    kpiDispensados: document.getElementById("kpi-dispensados"),
    kpiCatalogo: document.getElementById("kpi-catalogo"),
    tabHistoryCount: document.getElementById("tab-history-count"),
    formDispensar: document.getElementById("form-dispensar"),
    inputMedicamento: document.getElementById("input-medicamento"),
    inputFabricante: document.getElementById("input-fabricante"),
    inputCantidad: document.getElementById("input-cantidad"),
    listaMedicamentos: document.getElementById("lista-medicamentos"),
    listaFabricantes: document.getElementById("lista-fabricantes"),
    dispenseResult: document.getElementById("dispense-result"),
    unitInspector: document.getElementById("unit-inspector"),
    viewDispensadores: document.getElementById("view-dispensadores"),
    viewHistorial: document.getElementById("view-historial"),
    historyContent: document.getElementById("history-content"),
    inputBuscarHistorial: document.getElementById("input-buscar-historial"),
    btnReponerTodo: document.getElementById("btn-reponer-todo"),
    btnReset: document.getElementById("btn-reset"),
    btnDispensar: document.getElementById("btn-dispensar"),
    linkH2Console: document.getElementById("link-h2-console"),
    linkPortfolio: document.getElementById("link-portfolio"),
    wakeupBanner: document.getElementById("wakeup-banner"),
    wakeupMessage: document.getElementById("wakeup-message"),
    toastContainer: document.getElementById("toast-container")
};

async function apiFetch(path, options = {}) {
    const response = await fetch(`${API_BASE}${path}`, {
        credentials: "same-origin",
        headers: {
            "Content-Type": "application/json",
            ...(options.headers || {})
        },
        ...options
    });

    const data = await response.json().catch(() => null);
    if (!response.ok) {
        const message = data?.message || `Error HTTP ${response.status}`;
        const err = new Error(message);
        err.status = response.status;
        err.code = data?.status;
        throw err;
    }
    return data;
}

function showToast(message, type = "info") {
    const toast = document.createElement("div");
    toast.className = `toast ${type === "error" ? "toast-error" : type === "success" ? "toast-success" : ""}`;
    toast.textContent = message;
    el.toastContainer.appendChild(toast);
    setTimeout(() => toast.remove(), 3400);
}

async function refreshAll() {
    const [estado, dispensadores, dispensados] = await Promise.all([
        apiFetch("/estado"),
        apiFetch("/dispensadores"),
        apiFetch("/dispensados")
    ]);
    state.estado = estado;
    state.dispensadores = dispensadores;
    state.dispensados = dispensados;

    renderEstado();
    renderMainView();
    updateFabricantesDatalist();
}

function renderEstado() {
    const est = state.estado;
    if (!est) return;

    const pct = est.capacidadTotal > 0 ? Math.round((est.stockActual / est.capacidadTotal) * 100) : 0;
    el.sessionBadge.textContent = est.sessionIdResumen;
    el.kpiStock.textContent = est.stockActual;
    el.kpiCapacidad.textContent = `/ ${est.capacidadTotal}`;
    el.kpiProgress.style.width = `${pct}%`;
    el.kpiOcupacion.textContent = `${pct}%`;
    el.kpiDispensados.textContent = est.totalDispensados;
    el.kpiCatalogo.textContent = est.medicamentosEnDispensadores.length;
    el.tabHistoryCount.textContent = est.totalDispensados;

    el.listaMedicamentos.innerHTML = "";
    est.medicamentosEnDispensadores.forEach((med) => {
        const opt = document.createElement("option");
        opt.value = med;
        el.listaMedicamentos.appendChild(opt);
    });
}

function updateFabricantesDatalist() {
    if (!state.estado) return;
    const med = el.inputMedicamento.value.trim().toUpperCase();
    const mapa = state.estado.fabricantesPorMedicamento || {};
    let fabs = [];

    if (med && mapa[med]) {
        fabs = mapa[med];
    } else {
        const all = new Set();
        Object.values(mapa).forEach((list) => list.forEach((f) => all.add(f)));
        fabs = Array.from(all).sort();
    }

    el.listaFabricantes.innerHTML = "";
    fabs.forEach((fab) => {
        const opt = document.createElement("option");
        opt.value = fab;
        el.listaFabricantes.appendChild(opt);
    });
}

function renderMainView() {
    if (state.activeView === "history") {
        el.viewDispensadores.classList.add("hidden");
        el.viewHistorial.classList.remove("hidden");
        renderHistorial();
        return;
    }

    el.viewHistorial.classList.add("hidden");
    el.viewDispensadores.classList.remove("hidden");

    const lista = state.activeView === "all"
        ? state.dispensadores
        : state.dispensadores.filter((d) => String(d.numero) === state.activeView);

    el.viewDispensadores.classList.toggle("single-view", state.activeView !== "all");
    el.viewDispensadores.innerHTML = "";

    lista.forEach((dispensador) => {
        el.viewDispensadores.appendChild(createDispenserCard(dispensador));
    });
}

function createDispenserCard(dispensador) {
    const card = document.createElement("article");
    card.className = "dispenser-card";

    const header = document.createElement("div");
    header.className = "dispenser-header";

    const title = document.createElement("h3");
    title.className = "dispenser-title";
    title.textContent = `Dispensador ${dispensador.numero}`;

    const stock = document.createElement("span");
    stock.className = "dispenser-stock";
    stock.textContent = `${dispensador.stockActual} / ${dispensador.capacidadTotal}`;

    header.append(title, stock);
    card.appendChild(header);

    const grid = document.createElement("div");
    grid.className = "matrix-columns";

    dispensador.columnas.forEach((columna) => {
        const colEl = document.createElement("div");
        colEl.className = "matrix-column";

        // Mostrar de arriba (fila 5) hacia abajo (fila 0), igual que Dispensador.mostrarDispensador()
        for (let fila = dispensador.numFilas - 1; fila >= 0; fila--) {
            const unit = columna.celdas[fila];
            if (unit) {
                const cellBtn = document.createElement("button");
                cellBtn.type = "button";
                cellBtn.className = "slot-cell slot-filled";
                if (fila === 0) cellBtn.classList.add("next-out");
                if (unit.id === state.selectedUnitId) cellBtn.classList.add("selected");
                cellBtn.title = `${unit.nombre} #${unit.codigoUnidad} · ${unit.nombreFarmaceutica} · ${unit.indicaciones}`;

                const codeSpan = document.createElement("span");
                codeSpan.textContent = `#${unit.codigoUnidad}`;
                const fabSpan = document.createElement("span");
                fabSpan.className = "slot-fab";
                fabSpan.textContent = unit.nombreFarmaceutica;
                cellBtn.append(codeSpan, fabSpan);

                if (unit.necesitaReceta) {
                    const dot = document.createElement("span");
                    dot.className = "rx-dot";
                    dot.title = "Requiere receta";
                    cellBtn.appendChild(dot);
                }

                cellBtn.addEventListener("click", () => {
                    state.selectedUnitId = unit.id;
                    renderUnitInspector(unit);
                    renderMainView();
                });

                colEl.appendChild(cellBtn);
            } else {
                const empty = document.createElement("div");
                empty.className = "slot-cell slot-empty";
                empty.textContent = "----";
                colEl.appendChild(empty);
            }
        }

        const footer = document.createElement("div");
        footer.className = "column-footer";

        const medBtn = document.createElement("button");
        medBtn.type = "button";
        medBtn.className = "col-med-btn";
        medBtn.textContent = columna.nombreMedicamento || "---";
        medBtn.title = `Seleccionar ${columna.nombreMedicamento} para dispensar`;
        medBtn.addEventListener("click", () => {
            if (!columna.nombreMedicamento) return;
            el.inputMedicamento.value = columna.nombreMedicamento;
            el.inputFabricante.value = "";
            updateFabricantesDatalist();
            el.inputCantidad.focus();
        });

        const restockBtn = document.createElement("button");
        restockBtn.type = "button";
        restockBtn.className = "col-restock-btn";
        restockBtn.textContent = "+1";
        restockBtn.disabled = !columna.nombreMedicamento || columna.ocupadas >= columna.capacidad;
        restockBtn.title = `Reponer 1 unidad de ${columna.nombreMedicamento}`;
        restockBtn.addEventListener("click", () => handleReponerUno(columna.nombreMedicamento));

        footer.append(medBtn, restockBtn);
        colEl.appendChild(footer);
        grid.appendChild(colEl);
    });

    card.appendChild(grid);
    return card;
}

function renderUnitInspector(unit) {
    if (!unit) {
        el.unitInspector.className = "inspector-empty";
        el.unitInspector.textContent =
            "Selecciona cualquier unidad dentro de un dispensador para ver su lote, farmacéutica, indicaciones y si requiere receta.";
        return;
    }

    el.unitInspector.className = "inspector-card";
    el.unitInspector.innerHTML = "";

    const top = document.createElement("div");
    top.className = "inspector-top";

    const code = document.createElement("span");
    code.className = "inspector-code";
    code.textContent = `${unit.nombre} · #${unit.codigoUnidad}`;

    const badge = document.createElement("span");
    badge.className = `badge ${unit.necesitaReceta ? "badge-rx" : "badge-otc"}`;
    badge.textContent = unit.necesitaReceta ? "Con receta" : "Sin receta";

    top.append(code, badge);

    const rows = [
        ["Farmacéutica", unit.nombreFarmaceutica],
        ["Ubicación", `Dispensador ${unit.dispensadorNumero} · Col ${unit.columnaIndice + 1} · Fila ${unit.fila}`],
        ["Indicaciones", unit.indicaciones]
    ];

    el.unitInspector.appendChild(top);
    rows.forEach(([label, value]) => {
        const row = document.createElement("div");
        row.className = "inspector-row";
        const k = document.createElement("span");
        k.textContent = label;
        const v = document.createElement("strong");
        v.textContent = value;
        row.append(k, v);
        el.unitInspector.appendChild(row);
    });

    const quickFillBtn = document.createElement("button");
    quickFillBtn.type = "button";
    quickFillBtn.className = "btn btn-secondary btn-full";
    quickFillBtn.textContent = `Dispensar ${unit.nombre} (${unit.nombreFarmaceutica})`;
    quickFillBtn.addEventListener("click", () => {
        el.inputMedicamento.value = unit.nombre;
        el.inputFabricante.value = unit.nombreFarmaceutica;
        el.inputCantidad.value = "1";
        updateFabricantesDatalist();
        el.inputCantidad.focus();
    });
    el.unitInspector.appendChild(quickFillBtn);
}

function renderDispenseResult(res) {
    el.dispenseResult.classList.remove("hidden", "success", "partial", "error");
    if (res.dispensados === 0) {
        el.dispenseResult.classList.add("error");
    } else if (res.faltantes > 0) {
        el.dispenseResult.classList.add("partial");
    } else {
        el.dispenseResult.classList.add("success");
    }

    el.dispenseResult.innerHTML = "";
    const msg = document.createElement("div");
    msg.textContent = res.mensaje;
    el.dispenseResult.appendChild(msg);

    if (res.medicamentos && res.medicamentos.length > 0) {
        const tags = document.createElement("div");
        tags.className = "result-tags";
        res.medicamentos.forEach((m) => {
            const tag = document.createElement("span");
            tag.className = "result-tag";
            tag.textContent = m.etiqueta;
            tag.title = `${m.indicaciones} (Dispensador ${m.dispensadorNumero})`;
            tags.appendChild(tag);
        });
        el.dispenseResult.appendChild(tags);
    }
}

function renderHistorial() {
    const query = state.historyFilter.trim().toLowerCase();
    const filtrados = state.dispensados.filter((m) => {
        if (!query) return true;
        return (
            m.nombre.toLowerCase().includes(query) ||
            m.nombreFarmaceutica.toLowerCase().includes(query) ||
            String(m.codigoUnidad).includes(query) ||
            m.indicaciones.toLowerCase().includes(query)
        );
    });

    if (filtrados.length === 0) {
        el.historyContent.innerHTML = `<div class="empty-state">${
            state.dispensados.length === 0
                ? "Todavía no se ha dispensado ningún medicamento en esta sesión."
                : "No hay resultados que coincidan con el filtro."
        }</div>`;
        return;
    }

    const wrap = document.createElement("div");
    wrap.className = "table-wrap";

    const table = document.createElement("table");
    table.innerHTML = `
        <thead>
            <tr>
                <th>Etiqueta</th>
                <th>Medicamento</th>
                <th>Farmacéutica</th>
                <th>Indicaciones</th>
                <th>Receta</th>
                <th>Dispensador</th>
                <th>Hora</th>
            </tr>
        </thead>
    `;

    const tbody = document.createElement("tbody");
    filtrados.forEach((m) => {
        const tr = document.createElement("tr");
        const hora = m.dispensadoEn ? new Date(m.dispensadoEn).toLocaleTimeString("es-ES") : "-";
        tr.innerHTML = `
            <td><code>${escapeHtml(m.etiqueta)}</code></td>
            <td><strong>${escapeHtml(m.nombre)}</strong></td>
            <td>${escapeHtml(m.nombreFarmaceutica)}</td>
            <td>${escapeHtml(m.indicaciones)}</td>
            <td><span class="badge ${m.necesitaReceta ? "badge-rx" : "badge-otc"}">${m.necesitaReceta ? "Sí" : "No"}</span></td>
            <td>D${m.dispensadorNumero}</td>
            <td><code>${escapeHtml(hora)}</code></td>
        `;
        tbody.appendChild(tr);
    });

    table.appendChild(tbody);
    wrap.appendChild(table);
    el.historyContent.innerHTML = "";
    el.historyContent.appendChild(wrap);
}

function escapeHtml(text) {
    return String(text)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

async function handleDispensar(event) {
    event.preventDefault();
    const nombre = el.inputMedicamento.value.trim();
    const fabricante = el.inputFabricante.value.trim();
    const cantidad = Number.parseInt(el.inputCantidad.value, 10);

    if (!nombre) {
        showToast("Introduce el código del medicamento (ej. M05).", "error");
        return;
    }
    if (!Number.isInteger(cantidad) || cantidad < 1) {
        showToast("La cantidad debe ser un número entero mayor que 0.", "error");
        return;
    }

    el.btnDispensar.disabled = true;
    try {
        const res = await apiFetch("/dispensar", {
            method: "POST",
            body: JSON.stringify({
                nombre,
                cantidad,
                fabricante: fabricante || null
            })
        });
        renderDispenseResult(res);
        showToast(res.mensaje, res.dispensados > 0 ? "success" : "error");
        state.selectedUnitId = null;
        renderUnitInspector(null);
        await refreshAll();
    } catch (err) {
        showToast(err.message, "error");
    } finally {
        el.btnDispensar.disabled = false;
    }
}

async function handleReponerTodo() {
    el.btnReponerTodo.disabled = true;
    try {
        await apiFetch("/reponer", { method: "POST" });
        await refreshAll();
        showToast("Stock repuesto al 100% en los 4 dispensadores.", "success");
    } catch (err) {
        showToast(err.message, "error");
    } finally {
        el.btnReponerTodo.disabled = false;
    }
}

async function handleReponerUno(nombre) {
    try {
        const res = await apiFetch(`/reponer/${encodeURIComponent(nombre)}`, { method: "POST" });
        await refreshAll();
        showToast(res.mensaje, res.unidadesAnadidas > 0 ? "success" : "info");
    } catch (err) {
        showToast(err.message, "error");
    }
}

async function handleReset() {
    el.btnReset.disabled = true;
    try {
        await apiFetch("/reset", { method: "POST" });
        state.selectedUnitId = null;
        renderUnitInspector(null);
        el.dispenseResult.classList.add("hidden");
        await refreshAll();
        showToast("Nuevo MediBot creado para esta sesión con nuevo reparto de stock.", "success");
    } catch (err) {
        showToast(err.message, "error");
    } finally {
        el.btnReset.disabled = false;
    }
}

function bindEvents() {
    el.formDispensar.addEventListener("submit", handleDispensar);
    el.btnReponerTodo.addEventListener("click", handleReponerTodo);
    el.btnReset.addEventListener("click", handleReset);
    el.inputMedicamento.addEventListener("input", updateFabricantesDatalist);
    el.inputBuscarHistorial.addEventListener("input", (e) => {
        state.historyFilter = e.target.value;
        renderHistorial();
    });

    document.querySelectorAll(".tab").forEach((tab) => {
        tab.addEventListener("click", () => {
            document.querySelectorAll(".tab").forEach((t) => {
                t.classList.remove("active");
                t.setAttribute("aria-selected", "false");
            });
            tab.classList.add("active");
            tab.setAttribute("aria-selected", "true");
            state.activeView = tab.dataset.view;
            renderMainView();
        });
    });
}

function configureEnvironmentUi() {
    if (!IS_LOCAL_HOST && el.linkH2Console) {
        el.linkH2Console.classList.add("hidden");
    }
    if (el.linkPortfolio && window.location.hostname.endsWith("rodrigodiazq.com")) {
        el.linkPortfolio.href = "/";
    }
}

function setWakeupBanner(visible, message) {
    if (!el.wakeupBanner) return;
    if (message && el.wakeupMessage) {
        el.wakeupMessage.textContent = message;
    }
    el.wakeupBanner.classList.toggle("hidden", !visible);
}

function isRetryableWakeupError(err) {
    if (!err) return false;
    if (err.code === "WAKING_UP") return true;
    if (err.status === 502 || err.status === 503 || err.status === 504) return true;
    return err instanceof TypeError;
}

async function initialLoadWithWakeup() {
    const maxAttempts = 5;
    const retryDelayMs = 2500;
    const slowTimer = setTimeout(() => {
        setWakeupBanner(
            true,
            "Despertando servidor MediBot… Esto puede tardar unos segundos en el primer acceso."
        );
    }, 1500);

    try {
        for (let attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                await refreshAll();
                return;
            } catch (err) {
                if (!isRetryableWakeupError(err) || attempt === maxAttempts) {
                    throw err;
                }
                setWakeupBanner(
                    true,
                    `Despertando servidor MediBot (reintento ${attempt}/${maxAttempts - 1})…`
                );
                await new Promise((resolve) => setTimeout(resolve, retryDelayMs));
            }
        }
    } finally {
        clearTimeout(slowTimer);
        setWakeupBanner(false);
    }
}

document.addEventListener("DOMContentLoaded", async () => {
    configureEnvironmentUi();
    bindEvents();
    try {
        await initialLoadWithWakeup();
    } catch (err) {
        showToast(`No se pudo cargar MediBot: ${err.message}`, "error");
    }
});
