
"use strict";

/* =========================================
   UPTIMEOPS — MISSION CONTROL
   Application state and API integration
========================================= */

const $ = id => document.getElementById(id);

const state = {
    page: "overview",
    summary: null,
    applications: [],
    deployments: [],
    incidents: [],
    recoveries: [],
    security: [],
    jenkins: null,
    histories: {},
    refreshing: false,
    ready: false
};

const ACTIVE_DEPLOYMENTS = [
    "QUEUED",
    "BUILDING",
    "TESTING",
    "SCANNING",
    "DEPLOYING",
    "VERIFYING"
];

const PAGE_NAMES = {
    overview: "Overview",
    applications: "Applications",
    deployments: "Deployments",
    incidents: "Incidents",
    recoveries: "Recovery history",
    security: "Security scans"
};

/* =========================================
   UTILITIES
========================================= */

function escapeHtml(value) {

    return String(value ?? "—")
        .replace(/[&<>"']/g, character => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        }[character]));
}

function formatDate(value) {

    if (!value) return "—";

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) return "—";

    return date.toLocaleString("en-IN", {
        day: "2-digit",
        month: "short",
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit",
        hour12: false
    });
}

function formatDuration(start, end) {

    if (!start || !end) return "—";

    const seconds = Math.max(
        0,
        Math.round(
            (new Date(end) - new Date(start)) / 1000
        )
    );

    if (!Number.isFinite(seconds)) return "—";

    if (seconds < 60) return `${seconds}s`;

    if (seconds < 3600) {
        return `${Math.floor(seconds / 60)}m ${seconds % 60}s`;
    }

    return `${Math.floor(seconds / 3600)}h ${Math.floor(
        (seconds % 3600) / 60
    )}m`;
}

function statusBadge(status) {

    const value = String(status || "UNKNOWN");

    const cssClass = value.toLowerCase()
        .replace(/[^a-z0-9_]/g, "");

    return `
        <span class="badge ${cssClass}">
            ${escapeHtml(value.replaceAll("_", " "))}
        </span>
    `;
}

function emptyState(title, description, icon = "◇") {

    return `
        <div class="empty-state">
            <div class="empty-icon">${escapeHtml(icon)}</div>
            <h3>${escapeHtml(title)}</h3>
            <p>${escapeHtml(description)}</p>
        </div>
    `;
}

function detailRow(label, value) {

    return `
        <div class="detail-row">
            <span>${escapeHtml(label)}</span>
            <span>${escapeHtml(value)}</span>
        </div>
    `;
}

function detailSection(title, content) {

    return `
        <section class="detail-section">
            <h3>${escapeHtml(title)}</h3>
            ${content}
        </section>
    `;
}

function toast(message, type = "success") {

    const element = document.createElement("div");

    element.className = `toast ${type}`;

    element.textContent = message;

    $("toast-container").appendChild(element);

    setTimeout(() => element.remove(), 5000);
}

function safeBuildLink(buildId) {

    if (!/^[1-9][0-9]*$/.test(String(buildId))) {
        return "";
    }

    return `http://localhost:8080/job/uptimeops-deployment/${buildId}/console`;
}

function buildLink(buildId) {

    const url = safeBuildLink(buildId);

    if (!url) return "";

    return `
        <a class="secondary-button"
           href="${escapeHtml(url)}"
           target="_blank"
           rel="noopener noreferrer">
            Jenkins console ↗
        </a>
    `;
}

/* =========================================
   AUTHENTICATED API CLIENT
========================================= */

async function api(path, options = {}) {

    const response = await fetch(`/api${path}`, {
        ...options,

        credentials: "same-origin",

        cache: "no-store",

        headers: {
            Accept: "application/json",
            ...(options.headers || {})
        }
    });

    const text = await response.text();

    let data = null;

    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = null;
    }

    if (!response.ok) {

        if (response.status === 401) {
            throw new Error(
                "Authentication required. Reload the page and sign in."
            );
        }

        if (response.status === 403) {
            throw new Error(
                "Access denied or CSRF validation failed."
            );
        }

        const fieldErrors = data?.fieldErrors
            ? Object.values(data.fieldErrors).join(". ")
            : "";

        throw new Error(
            fieldErrors ||
            data?.message ||
            data?.error ||
            `Request failed: HTTP ${response.status}`
        );
    }

    return data;
}

async function mutate(path, method, body) {

    // Obtain a fresh CSRF token before modifying data.

    const csrf = await api("/csrf");

    if (!csrf?.token) {
        throw new Error("Unable to obtain CSRF token.");
    }

    return api(path, {
        method,

        headers: {
            "Content-Type": "application/json",

            [csrf.headerName || "X-XSRF-TOKEN"]:
                csrf.token
        },

        body: JSON.stringify(body)
    });
}

/* =========================================
   LOAD LIVE PLATFORM DATA
========================================= */

async function refreshAll(showNotification = false) {

    if (state.refreshing) return;

    state.refreshing = true;

    $("refresh-button").disabled = true;

    try {

        const [
            summary,
            applications,
            deployments,
            incidents,
            recoveries,
            security
        ] = await Promise.all([

            api("/dashboard/summary"),
            api("/applications"),
            api("/deployments"),
            api("/incidents"),
            api("/recoveries"),
            api("/security-scans")

        ]);

        Object.assign(state, {
            summary,
            applications,
            deployments,
            incidents,
            recoveries,
            security
        });

        const jenkinsPromise = api("/jenkins/status")
            .catch(() => null);

        const monitored = applications.filter(
            application => application.monitoringEnabled
        );

        const historyPromise = Promise.all(

            monitored.map(async application => {

                try {

                    const checks = await api(
                        `/applications/${application.id}/health-checks`
                    );

                    return [application.id, checks];

                } catch {

                    return [application.id, null];
                }
            })
        );

        const [jenkins, historyEntries] =
            await Promise.all([
                jenkinsPromise,
                historyPromise
            ]);

        state.jenkins = jenkins;

        state.histories = Object.fromEntries(
            historyEntries
        );

        state.ready = true;

        updateConnection(true);

        updateNavigation();

        renderCurrentPage();

        if (showNotification) {
            toast("Dashboard updated.");
        }

    } catch (error) {

        updateConnection(false);

        if (!state.ready) {

            $("dashboard-cards").innerHTML = emptyState(
                "Unable to load platform",
                error.message
            );
        }

        if (showNotification || !state.ready) {
            toast(error.message, "error");
        }

    } finally {

        state.refreshing = false;

        $("refresh-button").disabled = false;
    }
}

function updateConnection(online) {

    const element = $("platform-status");

    element.className =
        `connection-status ${online ? "online" : "offline"}`;

    element.innerHTML = `
        <span class="status-dot"></span>
        ${online ? "API connected" : "Connection lost"}
    `;

    $("last-updated").textContent = online

        ? `Updated ${new Date().toLocaleTimeString("en-IN")}`

        : "Data may be outdated";

    $("node-backend-status").textContent = online

        ? "Connected"

        : "Unavailable";

    $("node-database-status").textContent = online

        ? "Data accessible"

        : "Unverified";

    $("node-jenkins-status").textContent =

        online &&
        state.jenkins?.connected &&
        state.jenkins?.authenticated &&
        state.jenkins?.jobExists

            ? "Ready"

            : "Unverified";
}

function updateNavigation() {

    $("nav-app-count").textContent =
        state.summary.applications.total;

    $("nav-incident-count").textContent =
        activeIncidentCount();
}

function activeIncidentCount() {

    const incidents = state.summary?.incidents || {};

    return (
        (incidents.open || 0) +
        (incidents.recovering || 0) +
        (incidents.recovery_failed || 0)
    );
}

/* =========================================
   PAGE NAVIGATION
========================================= */

function navigate(page) {

    if (!PAGE_NAMES[page]) page = "overview";

    state.page = page;

    document.querySelectorAll(".page")
        .forEach(section => {

            section.hidden =
                section.id !== `page-${page}`;
        });

    document.querySelectorAll(".nav-item")
        .forEach(button => {

            const active =
                button.dataset.page === page;

            button.classList.toggle("active", active);

            if (active) {
                button.setAttribute("aria-current", "page");
            } else {
                button.removeAttribute("aria-current");
            }
        });

    $("breadcrumb-page").textContent = PAGE_NAMES[page];

    $("sidebar").classList.remove("open");

    if (location.hash !== `#${page}`) {
        history.replaceState(null, "", `#${page}`);
    }

    window.scrollTo({
        top: 0,
        behavior: "instant"
    });

    renderCurrentPage();
}

function renderCurrentPage() {

    if (!state.ready) return;

    const renderers = {

        overview: renderOverview,
        applications: renderApplications,
        deployments: renderDeployments,
        incidents: renderIncidents,
        recoveries: renderRecoveries,
        security: renderSecurity
    };

    renderers[state.page]?.();
}

/* =========================================
   MISSION CONTROL OVERVIEW
========================================= */

function metricCard(label, value, description,
                    page, icon, style = "") {

    return `
        <button class="metric-card ${style}"
                data-page="${page}">

            <span class="metric-heading">
                ${escapeHtml(label)}
                <span class="metric-icon">${icon}</span>
            </span>

            <strong class="metric-value">
                ${String(value).padStart(2, "0")}
            </strong>

            <span class="metric-footer">
                ${escapeHtml(description)} ↗
            </span>

        </button>
    `;
}

function renderOverview() {

    const summary = state.summary;

    const apps = summary.applications;
    const deployments = summary.deployments;
    const security = summary.security;

    $("dashboard-cards").innerHTML = [

        metricCard(
            "REGISTERED SERVICES",
            apps.total,
            `${apps.managed} managed · ${apps.external} external`,
            "applications",
            "▣"
        ),

        metricCard(
            "HEALTHY SERVICES",
            apps.up,
            `${apps.down} unavailable · ${apps.unknown} unknown`,
            "applications",
            "◈",
            "accent"
        ),

        metricCard(
            "DEPLOYMENT REQUESTS",
            deployments.total,
            `${deployments.success} deployed · ${deployments.test_completed} tests`,
            "deployments",
            "⇧"
        ),

        metricCard(
            "ACTIVE INCIDENTS",
            activeIncidentCount(),
            `${summary.incidents.resolved} resolved`,
            "incidents",
            "◇",
            activeIncidentCount() ? "danger" : ""
        )

    ].join("");

    renderHealthChart(apps);

    renderActivityFeed();
}

function renderHealthChart(apps) {

    const total = apps.total || 0;

    const up = total ? apps.up / total * 100 : 0;

    const down = total
        ? (apps.up + apps.down) / total * 100
        : 0;

    $("health-chart").innerHTML = `
        <div class="health-ring"
             style="--up:${up}%;--down:${down}%">

            <div class="ring-center">

                <strong>${total ? Math.round(up) + "%" : "—"}</strong>

                <small>Currently healthy</small>

            </div>

        </div>
    `;

    $("health-legend").innerHTML = [

        ["Healthy", apps.up, "up"],
        ["Unavailable", apps.down, "down"],
        ["Unknown", apps.unknown, "unknown"]

    ].map(([label, value, css]) => `

        <div class="legend-row">
            <span class="legend-dot ${css}"></span>
            ${label}
            <strong>${value}</strong>
        </div>

    `).join("") + `

        <p class="form-hint">
            Current service health distribution.
            Individual uptime history is available
            in the Applications section.
        </p>
    `;
}

function renderActivityFeed() {

    const events = [];

    state.deployments.forEach(deployment => {

        events.push({
            title: `${deployment.applicationName} — ${deployment.status}`,
            description: deployment.message,
            date: deployment.updatedAt,
            icon: "⇧"
        });
    });

    state.incidents.forEach(incident => {

        events.push({
            title: `${incident.applicationName} — ${incident.status}`,
            description: incident.resolutionMessage ||
                incident.description,
            date: incident.resolvedAt ||
                incident.lastSeenAt,
            icon: "◇"
        });
    });

    state.recoveries.forEach(recovery => {

        events.push({
            title: `${recovery.applicationName} — ${recovery.action}`,
            description: recovery.outcome,
            date: recovery.completedAt ||
                recovery.createdAt,
            icon: "↻"
        });
    });

    state.security.forEach(scan => {

        events.push({
            title: `Trivy scan — ${scan.status}`,
            description: scan.imageTag,
            date: scan.scannedAt,
            icon: "⬡"
        });
    });

    events.sort(
        (a, b) => new Date(b.date) - new Date(a.date)
    );

    $("activity-feed").innerHTML = events.length

        ? events.slice(0, 8).map(event => `

            <div class="activity-row">

                <span class="activity-icon">
                    ${event.icon}
                </span>

                <div class="activity-info">

                    <strong>
                        ${escapeHtml(event.title)}
                    </strong>

                    <p>
                        ${escapeHtml(event.description)}
                    </p>

                </div>

                <span class="activity-time">
                    ${formatDate(event.date)}
                </span>

            </div>

        `).join("")

        : emptyState(
            "No activity recorded",
            "Platform events will appear here."
        );
}

/* =========================================
   INTERACTIVE INFRASTRUCTURE TOPOLOGY
========================================= */

const topologyDetails = {

    backend: {

        title: "Spring Boot — Control plane",

        description:
            "Receives authenticated API requests, registers " +
            "applications, schedules health checks, triggers " +
            "Jenkins and processes infrastructure callbacks."
    },

    jenkins: {

        title: "Jenkins — Continuous delivery",

        description:
            "Executes approved pipeline jobs and reports " +
            "deployment progress through authenticated webhooks."
    },

    kubernetes: {

        title: "AWS EC2 / K3s — Workload cluster",

        description:
            "Hosts containerized applications using Kubernetes " +
            "Deployments, Services, health probes and autoscaling. " +
            "Live cluster metrics are available through monitoring tools."
    },

    database: {

        title: "MySQL — Persistent operational records",

        description:
            "Stores applications, health checks, deployments, " +
            "incidents, recovery attempts and security scan results."
    },

    recovery: {

        title: "Recovery engine — Automated remediation",

        description:
            "Observes Kubernetes workloads, identifies failures " +
            "and performs supported recovery actions with bounded " +
            "retries and post-recovery health verification."
    },

    monitoring: {

        title: "Prometheus and Grafana — Observability",

        description:
            "Prometheus collects application metrics. Grafana " +
            "visualizes workload performance and infrastructure health."
    }
};

function inspectNode(node) {

    const information = topologyDetails[node];

    if (!information) return;

    document.querySelectorAll(".topology-node")
        .forEach(button => {

            button.classList.toggle(
                "selected",
                button.dataset.node === node
            );
        });

    let additional = "";

    if (node === "jenkins") {

        additional = state.jenkins?.jobExists &&
            state.jenkins?.authenticated

            ? " Jenkins connection and job verified."

            : " Jenkins connection is not currently verified.";
    }

    if (node === "database" && state.summary) {

        additional =
            ` Currently storing ${state.summary.applications.total}` +
            ` applications and ${state.summary.deployments.total}` +
            " deployment requests.";
    }

    $("topology-details").innerHTML = `

        <span class="detail-indicator">◈</span>

        <div>

            <strong>
                ${escapeHtml(information.title)}
            </strong>

            <p>
                ${escapeHtml(
                    information.description + additional
                )}
            </p>

        </div>
    `;
}

/* =========================================
   APPLICATION MANAGEMENT
========================================= */

function renderApplications() {

    const search = $("application-search")
        .value.trim().toLowerCase();

    const filter = $("application-filter").value;

    const applications = state.applications.filter(app => {

        const matchesSearch =
            app.name.toLowerCase().includes(search) ||
            (app.description || "")
                .toLowerCase().includes(search);

        const matchesFilter =
            filter === "ALL" ||
            app.status === filter ||
            app.type === filter;

        return matchesSearch && matchesFilter;
    });

    $("applications-grid").innerHTML = applications.length

        ? applications.map(applicationCard).join("")

        : emptyState(
            "No matching applications",
            "Register a service or change your search filters.",
            "▣"
        );
}

function heartbeat(applicationId) {

    const history = state.histories[applicationId];

    if (!Array.isArray(history) || !history.length) {

        return `
            <p class="form-hint">
                ${history === null
                    ? "Health history could not be loaded."
                    : "No health checks available yet."}
            </p>
        `;
    }

    const checks = [...history]

        .sort((a, b) =>
            new Date(a.checkedAt) - new Date(b.checkedAt)
        )

        .slice(-30);

    return `
        <div class="heartbeat">

            ${checks.map(check => {

                const css = check.status === "UP"
                    ? "up"
                    : "down";

                const label =
                    `${check.status} | ` +
                    `${formatDate(check.checkedAt)} | ` +
                    `${check.responseTimeMs ?? "—"} ms`;

                return `
                    <button
                        class="heartbeat-segment ${css}"
                        title="${escapeHtml(label)}"
                        aria-label="${escapeHtml(label)}"
                        data-check-info="${escapeHtml(label)}">
                    </button>
                `;

            }).join("")}

        </div>

        <div class="heartbeat-label">
            <span>Earlier</span>
            <span>Latest · ${checks.length} checks</span>
        </div>
    `;
}

function applicationCard(app) {

    const managed = app.type === "MANAGED";

    const deployable =
        managed && app.name === "demoshop-managed";

    const active = state.deployments.some(deployment =>

        deployment.applicationId === app.id &&
        ACTIVE_DEPLOYMENTS.includes(deployment.status)
    );

    return `
        <article class="application-card">

            <div class="application-header">

                <div class="application-identity">

                    <span class="application-symbol">
                        ${managed ? "▣" : "◎"}
                    </span>

                    <div>

                        <h3>${escapeHtml(app.name)}</h3>

                        <span class="application-type">
                            ${escapeHtml(app.type)}
                        </span>

                    </div>

                </div>

                ${statusBadge(app.status)}

            </div>

            <p class="application-description">
                ${escapeHtml(
                    app.description || "No description provided."
                )}
            </p>

            <div class="application-meta">

                <span>
                    Monitoring:
                    ${app.monitoringEnabled
                        ? '<span class="text-green">Enabled</span>'
                        : "Disabled"}
                </span>

                <span>
                    Recovery:
                    ${!managed
    ? "Not applicable"
    : app.autoRecoveryEnabled
        ? "Enabled"
        : "Disabled"}
                </span>

            </div>

            ${heartbeat(app.id)}

            <p class="form-hint">
                Last checked:
                ${formatDate(app.lastCheckedAt)}
            </p>

            <div class="card-actions">

                <button class="secondary-button"
                        data-action="inspect-app"
                        data-id="${app.id}">
                    Inspect ↗
                </button>

                ${!managed ? `

    <button class="secondary-button"
            style="color:#ef7777;border-color:#874747"
            data-action="remove-app"
            data-id="${app.id}">

        Remove

    </button>

` : ""}

                ${!managed ? `

                    <button class="secondary-button"
                            data-action="toggle-monitoring"
                            data-id="${app.id}">

                        ${app.monitoringEnabled
                            ? "Pause monitoring"
                            : "Enable monitoring"}

                    </button>

                ` : ""}

                ${managed && app.serviceUrl ? `

                    <button class="secondary-button"
                            data-action="toggle-recovery"
                            data-id="${app.id}">

                        ${app.autoRecoveryEnabled
                            ? "Disable recovery"
                            : "Enable recovery"}

                    </button>

                ` : ""}

                ${deployable ? `

                    <button class="primary-button"
                            data-action="deploy"
                            data-id="${app.id}"
                            ${active ? "disabled" : ""}>

                        ${active
                            ? "Deployment active"
                            : "Deploy ⇧"}

                    </button>

                ` : ""}

            </div>

        </article>
    `;
}


function suggestedHealthAction(check) {

    if (!check) return "Wait for the next monitoring cycle.";

    if (check.status === "UP") {
        return "No corrective action required.";
    }

    const code = Number(check.httpStatusCode);
    const message = String(check.message || "").toLowerCase();

    if (code >= 300 && code < 400) {
        return "Register the final HTTPS destination URL.";
    }

    if (code === 401 || code === 403) {
        return "Check endpoint permissions and authentication.";
    }

    if (code === 404) {
        return "Verify that the registered URL and endpoint path are correct.";
    }

    if (code === 429) {
        return "Check server rate limits. Pause monitoring if necessary.";
    }

    if (code >= 500) {
        return "Check application logs, hosting provider and upstream services.";
    }

    if (message.includes("dns")) {
        return "Verify domain DNS records and public network accessibility.";
    }

    if (message.includes("ssl") || message.includes("tls")) {
        return "Check certificate validity and TLS configuration.";
    }

    if (message.includes("timeout") || message.includes("timed out")) {
        return "Check server responsiveness and network connectivity.";
    }

    if (message.includes("restricted")) {
        return "Verify that the endpoint complies with the monitoring security policy.";
    }

    return "Check whether the application server is running and reachable.";
}


function responseTimeChart(history) {

    const checks = [...history]
        .filter(c =>
            c.responseTimeMs != null &&
            Number.isFinite(Number(c.responseTimeMs))
        )
        .sort((a, b) =>
            new Date(a.checkedAt) - new Date(b.checkedAt)
        )
        .slice(-30);

    if (!checks.length) {
        return '<p class="form-hint">No response time data available.</p>';
    }

    const maximum = Math.max(
        1,
        ...checks.map(c => Number(c.responseTimeMs))
    );

    const scale = Math.ceil(maximum / 100) * 100;

    const points = checks.map((check, index) => {

        const x = 48 + index * 292 /
            Math.max(1, checks.length - 1);

        const y = 130 -
            (Number(check.responseTimeMs) / scale) * 105;

        return {
            x,
            y,
            check
        };
    });

    const line = points
        .map(p => `${p.x},${p.y}`)
        .join(" ");

    return `
        <svg viewBox="0 0 360 160"
             style="width:100%;height:auto;margin-top:12px"
             role="img"
             aria-label="Health check response time history">

            ${[0, 0.25, 0.5, 0.75, 1].map(ratio => {

                const y = 130 - ratio * 105;

                return `
                    <line x1="48" y1="${y}"
                          x2="340" y2="${y}"
                          stroke="#777"
                          stroke-opacity="0.25"
                          stroke-dasharray="3 4"/>

                    <text x="42" y="${y + 4}"
                          fill="currentColor"
                          font-size="9"
                          text-anchor="end">
                        ${Math.round(scale * ratio)}
                    </text>
                `;

            }).join("")}

            <text x="48" y="12"
                  fill="currentColor"
                  font-size="10">Milliseconds</text>

            <polyline points="${line}"
                      fill="none"
                      stroke="#a3cf62"
                      stroke-width="2"
                      stroke-linejoin="round"/>

            ${points.map(p => `
                <circle cx="${p.x}"
                        cy="${p.y}"
                        r="3"
                        fill="${p.check.status === "UP"
                            ? "#a3cf62"
                            : "#ef6464"}">
                    <title>
                        ${escapeHtml(formatDate(p.check.checkedAt))}
                        — ${Number(p.check.responseTimeMs)} ms
                        — ${escapeHtml(p.check.status)}
                    </title>
                </circle>
            `).join("")}

            <text x="48" y="150"
                  fill="currentColor"
                  font-size="9">Earlier</text>

            <text x="340" y="150"
                  fill="currentColor"
                  font-size="9"
                  text-anchor="end">Latest</text>

        </svg>

        <p class="form-hint">
            Last ${checks.length} recorded checks.
            Green: successful. Red: failed.
            Failed checks show elapsed time before failure.
        </p>
    `;
}


async function loadManagedMetrics(id) {

    const target = $("inspection-managed-metrics");

    if (!target) return;

    const grafanaLink = `
        <a class="secondary-button"
           href="http://40.192.100.121:30300"
           target="_blank"
           rel="noopener noreferrer">
            Open Grafana dashboard ↗
        </a>
    `;

    target.innerHTML = `
        <h3>Application performance metrics</h3>
        <p class="form-hint">
            Fetching latest Prometheus metrics...
        </p>
    `;

    try {

        const data = await api(
            `/applications/${id}/metrics`
        );

        if (!target.isConnected) return;

        if (!data?.available) {

            target.innerHTML = `

                <h3>Application performance metrics</h3>

                <p class="form-hint">
                    ${escapeHtml(
                        data?.message ||
                        "Prometheus data unavailable"
                    )}
                </p>

                ${grafanaLink}
            `;

            return;
        }

        const m = data.metrics || {};

        const formatMetric = (value, unit, decimals = 2) => {

            if (value == null ||
                !Number.isFinite(Number(value))) {

                return "N/A";
            }

            return `${Number(value).toFixed(decimals)} ${unit}`;
        };

        const metrics = [

            [
                "Scrape health",
                m.scrapeHealth === 1
                    ? "UP"
                    : m.scrapeHealth === 0
                        ? "DOWN"
                        : "N/A"
            ],

            [
                "CPU utilization",
                formatMetric(m.cpuPercent, "%")
            ],

            [
                "JVM heap memory",
                formatMetric(m.heapMemoryMiB, "MiB")
            ],

            [
                "HTTP request rate",
                formatMetric(m.requestsPerSecond, "req/s")
            ],

            [
                "Average HTTP latency",
                formatMetric(m.averageLatencyMs, "ms")
            ],

            [
                "Active JVM threads",
                formatMetric(m.activeJvmThreads, "", 0)
            ]

        ];

        target.innerHTML = `

            <h3>Application performance metrics</h3>

            <p class="form-hint">
                Source: Prometheus · Latest samples
            </p>

            <div style="
                display:grid;
                grid-template-columns:repeat(2,minmax(0,1fr));
                gap:10px;
                margin:15px 0;
            ">

                ${metrics.map(([label,value]) => `

                    <div class="record-card"
                         style="padding:12px">

                        <p class="form-hint">
                            ${escapeHtml(label)}
                        </p>

                        <strong style="font-size:20px">
                            ${escapeHtml(value)}
                        </strong>

                    </div>

                `).join("")}

            </div>

            ${detailRow(
                "Discovered targets",
                data.instances?.length ?? 0
            )}

            ${detailRow(
                "Fetched at",
                formatDate(data.checkedAt)
            )}

            <p class="form-hint">
                Request rate and latency use a five-minute
                window. Scrape health is distinct from HTTP
                application availability.
            </p>

            ${grafanaLink}
        `;

    } catch {

        if (!target.isConnected) return;

        target.innerHTML = `

            <h3>Application performance metrics</h3>

            <p class="form-hint">
                Unable to retrieve Prometheus metrics.
                Check whether the monitoring server is running.
            </p>

            ${grafanaLink}
        `;
    }
}

async function removeApplication(id) {

    const app = state.applications.find(
        a => a.id === id
    );

    if (!app || app.type !== "EXTERNAL") {
        return;
    }

    const confirmed = window.confirm(

        `Remove "${app.name}" from UptimeOps?\n\n` +

        "Monitoring will stop and the application " +
        "will be removed from the active dashboard.\n\n" +

        "Historical records will be preserved."

    );

    if (!confirmed) return;

    try {

        await mutate(
            `/applications/${id}`,
            "DELETE"
        );

        toast("Application removed successfully.");

        await refreshAll();

    } catch (error) {

        toast(error.message, "error");
    }
}


async function inspectApplication(id) {

    const app = state.applications.find(
        a => Number(a.id) === Number(id)
    );

    if (!app) {
        toast("Application not found.", "error");
        return;
    }

    const dialog = $("inspection-dialog");
    const content = $("inspection-content");

    if (!dialog || !content) {
        toast("Inspection panel not found.", "error");
        return;
    }

    $("inspection-title").textContent = app.name;

    content.innerHTML = `

        ${statusBadge(app.status)}

        ${detailSection("Application configuration",

            detailRow("Application ID", app.id) +

            detailRow("Type", app.type) +

            detailRow("Description", app.description) +

            detailRow("Health endpoint", app.healthUrl) +

            detailRow("Repository", app.repositoryUrl) +

            detailRow("Branch", app.branch) +

            detailRow("Service URL", app.serviceUrl) +

            detailRow("Namespace", app.namespace) +

            detailRow(
                "Monitoring",
                app.monitoringEnabled ? "Enabled" : "Paused"
            ) +

            detailRow(
                "Automatic recovery",
                app.type === "EXTERNAL"
                    ? "Not applicable"
                    : app.autoRecoveryEnabled
                        ? "Enabled"
                        : "Disabled"
            ) +

            detailRow(
                "Last checked",
                formatDate(app.lastCheckedAt)
            )
        )}

        <div id="inspection-health-summary"
             class="detail-section">

            <h3>24-hour availability</h3>

            <p class="form-hint">
                Loading availability...
            </p>

        </div>

        <div id="inspection-diagnosis"
             class="detail-section">

            <h3>Latest health diagnosis</h3>

            <p class="form-hint">
                Loading health diagnosis...
            </p>

        </div>

        <div id="inspection-performance"
             class="detail-section">

            <h3>Response time history</h3>

            <p class="form-hint">
                Loading response time data...
            </p>

        </div>

        ${app.type === "MANAGED" ? `

            <div id="inspection-managed-metrics"
                 class="detail-section">

                <h3>Application performance metrics</h3>

                <p class="form-hint">
                    Loading Prometheus metrics...
                </p>

            </div>

        ` : ""}

        <div id="inspection-recent-checks"
             class="detail-section">

            <h3>Recent health checks</h3>

            <p class="form-hint">
                Loading recent checks...
            </p>

        </div>

    `;

    // Always open the dialog for every application type.
    // Never place this inside the MANAGED condition.

    if (!dialog.open) {
        dialog.showModal();
    }

    content.scrollTop = 0;
    dialog.scrollTop = 0;

    const summaryTarget =
        $("inspection-health-summary");

    const diagnosisTarget =
        $("inspection-diagnosis");

    const performanceTarget =
        $("inspection-performance");

    const checksTarget =
        $("inspection-recent-checks");

    // Fetch managed infrastructure metrics separately.

    if (app.type === "MANAGED") {

        loadManagedMetrics(app.id).catch(error => {

            console.error(
                "Managed metrics error:",
                error
            );

        });
    }

    // Load availability independently.

    const availabilityTask = (async () => {

        try {

            const availability = await api(
                `/applications/${app.id}/availability?hours=24`
            );

            if (!summaryTarget.isConnected ||
                !dialog.open) {

                return;
            }

            const rows = Object.entries(
                availability || {}
            )

                .filter(([, value]) =>
                    value === null ||
                    typeof value !== "object"
                )

                .map(([key, value]) =>

                    detailRow(

                        key.replace(
                            /([A-Z])/g,
                            " $1"
                        ),

                        value

                    )

                ).join("");

            summaryTarget.innerHTML = `

                <h3>24-hour availability</h3>

                ${rows || `
                    <p class="form-hint">
                        No availability data yet.
                    </p>
                `}

                <p class="form-hint">
                    Calculated from recorded health checks.
                </p>

            `;

        } catch (error) {

            console.error(
                "Availability error:",
                error
            );

            if (!summaryTarget.isConnected) return;

            summaryTarget.innerHTML = `

                <h3>24-hour availability</h3>

                <p class="form-hint">
                    ${escapeHtml(error.message)}
                </p>

            `;
        }

    })();

    // Load health history independently.

    const historyTask = (async () => {

        try {

            const result = await api(
                `/applications/${app.id}/health-checks`
            );

            if (!dialog.open ||
                !diagnosisTarget.isConnected ||
                !performanceTarget.isConnected ||
                !checksTarget.isConnected) {

                return;
            }

            const history = Array.isArray(result)

                ? [...result].sort(
                    (a, b) =>
                        new Date(b.checkedAt) -
                        new Date(a.checkedAt)
                )

                : [];

            state.histories[app.id] = history;

            const latest = history[0];

            const activeIncidents =
                state.incidents.filter(incident =>

                    Number(incident.applicationId) ===
                    Number(app.id) &&

                    [
                        "OPEN",
                        "RECOVERING",
                        "RECOVERY_FAILED"
                    ].includes(incident.status)

                );

            // Latest diagnostic information.

            diagnosisTarget.innerHTML = `

                <h3>Latest health diagnosis</h3>

                ${heartbeat(app.id)}

                ${latest ? `

                    <div style="margin-top:15px">

                        ${statusBadge(latest.status)}

                    </div>

                    ${detailRow(

                        "HTTP status",

                        latest.httpStatusCode ??
                            "No HTTP response"

                    )}

                    ${detailRow(

                        "Elapsed time",

                        latest.responseTimeMs == null

                            ? "Unavailable"

                            : `${latest.responseTimeMs} ms`

                    )}

                    ${detailRow(

                        "Observed result",

                        latest.message ||
                            "No diagnostic message"

                    )}

                    ${detailRow(

                        "Checked at",

                        formatDate(latest.checkedAt)

                    )}

                    ${detailRow(

                        "Suggested action",

                        app.monitoringEnabled

                            ? suggestedHealthAction(latest)

                            : "Monitoring paused. Historical result."

                    )}

                ` : `

                    <p class="form-hint">
                        No health checks recorded yet.
                    </p>

                `}

                ${detailRow(

                    "Active incidents in recent records",

                    activeIncidents.length

                )}

                ${activeIncidents.map(incident => `

                    <div class="record-card"
                         style="margin-top:12px;padding:12px">

                        ${statusBadge(incident.status)}

                        <h3>
                            ${escapeHtml(incident.title)}
                        </h3>

                        <p>
                            ${escapeHtml(incident.description)}
                        </p>

                        ${detailRow(

                            "Failure observations",

                            incident.failureCount

                        )}

                        ${detailRow(

                            "Detected at",

                            formatDate(incident.detectedAt)

                        )}

                    </div>

                `).join("")}

            `;

            // Response time visualization.

            performanceTarget.innerHTML = `

                <h3>Response time history</h3>

                ${responseTimeChart(history)}

            `;

            // Recent health check records.

            checksTarget.innerHTML = `

                <h3>Recent health checks</h3>

                ${history.length

                    ? history.slice(0, 10).map(check => `

                        <div class="record-card"
                             style="margin-top:10px;padding:12px">

                            ${statusBadge(check.status)}

                            ${detailRow(

                                "Checked at",

                                formatDate(check.checkedAt)

                            )}

                            ${detailRow(

                                "HTTP status",

                                check.httpStatusCode ??
                                    "No response"

                            )}

                            ${detailRow(

                                "Elapsed time",

                                check.responseTimeMs == null

                                    ? "Unavailable"

                                    : `${check.responseTimeMs} ms`

                            )}

                            <p class="form-hint">

                                ${escapeHtml(check.message)}

                            </p>

                        </div>

                    `).join("")

                    : `

                        <p class="form-hint">
                            No health checks available.
                        </p>

                    `

                }

            `;

        } catch (error) {

            console.error(
                "Inspection health history error:",
                error
            );

            [
                diagnosisTarget,
                performanceTarget,
                checksTarget

            ].forEach(target => {

                if (!target.isConnected) return;

                target.innerHTML = `

                    <h3>Health information unavailable</h3>

                    <p class="form-hint">

                        ${escapeHtml(error.message)}

                    </p>

                `;

            });
        }

    })();

    await Promise.allSettled([
        availabilityTask,
        historyTask
    ]);
}


/* =========================================
   APPLICATION REGISTRATION
========================================= */

function openRegistration() {

    $("registration-form").reset();

    $("registration-error").hidden = true;

    updateRegistrationFields();

    $("registration-dialog").showModal();
}

function updateRegistrationFields() {

    const managed = $("app-type").value === "MANAGED";

    $("external-fields").hidden = managed;

    $("managed-fields").hidden = !managed;
}

async function registerApplication(event) {

    event.preventDefault();

    const form = event.currentTarget;

    const submit = form.querySelector('[type="submit"]');

    const errorBox = $("registration-error");

    const managed = $("app-type").value === "MANAGED";

    const body = {

        name: $("app-name").value.trim(),

        description:
            $("app-description").value.trim(),

        type: $("app-type").value,

        repositoryUrl: managed
            ? $("app-repository").value
            : null,

        branch: managed
            ? $("app-branch").value
            : null,

        healthUrl: managed
            ? null
            : $("app-health-url").value.trim()
    };

    errorBox.hidden = true;

    submit.disabled = true;

    submit.textContent = "Registering...";

    try {

        await mutate(
            "/applications",
            "POST",
            body
        );

        $("registration-dialog").close();

        toast("Application registered successfully.");

        await refreshAll();

        navigate("applications");

    } catch (error) {

        errorBox.textContent = error.message;

        errorBox.hidden = false;

    } finally {

        submit.disabled = false;

        submit.textContent = "Register application";
    }
}

async function toggleRecovery(id) {

    const app = state.applications.find(a => a.id === id);

    if (!app || app.type !== "MANAGED") return;

    if (app.autoRecoveryEnabled && !window.confirm(
        `Disable automatic recovery for ${app.name}?`
    )) {
        return;
    }

    try {

        await mutate(
            `/applications/${id}/auto-recovery`,
            "PUT",
            { enabled: !app.autoRecoveryEnabled }
        );

        toast("Automatic recovery configuration updated.");

        await refreshAll();

    } catch (error) {

        toast(error.message, "error");
    }
}

async function toggleMonitoring(id) {

    const app = state.applications.find(a => a.id === id);

    if (!app) return;

    if (app.monitoringEnabled && !window.confirm(
        `Pause monitoring for ${app.name}?`
    )) {
        return;
    }

    try {

        await mutate(

            `/applications/${id}/monitoring`,

            "PUT",

            { enabled: !app.monitoringEnabled }
        );

        toast("Monitoring configuration updated.");

        await refreshAll();

    } catch (error) {

        toast(error.message, "error");
    }
}

/* =========================================
   DEPLOYMENT MANAGEMENT
========================================= */

function pipelineStages(deployment) {

    const stages = [
        ["QUEUED", "Queued"],
        ["BUILDING", "Build"],
        ["TESTING", "Test"],
        ["SCANNING", "Scan"],
        ["DEPLOYING", "Deploy"],
        ["VERIFYING", "Verify"],
        ["SUCCESS", "Complete"]
    ];

    const currentIndex = stages.findIndex(
        stage => stage[0] === deployment.status
    );

    // Only confirmed lifecycle information is shown.
    // An integration test never completes cloud stages.

    return `
        <div class="pipeline-stages">

            ${stages.map(([status, label], index) => {

                let css = "";

                let marker = index + 1;

                if (deployment.status === "TEST_COMPLETED") {

                    if (index <= 2) {
                        css = "completed";
                        marker = "✓";
                    }

                } else if (
                    deployment.status === "SUCCESS"
                ) {

                    css = "completed";
                    marker = "✓";

                } else if (currentIndex >= 0) {

                    if (index < currentIndex) {

                        css = "completed";
                        marker = "✓";

                    } else if (index === currentIndex) {

                        css = "current";
                    }
                }

                return `
                    <div class="pipeline-stage ${css}"
                         title="${label}">

                        <span class="stage-circle">
                            ${marker}
                        </span>

                        <span>${label}</span>

                    </div>
                `;

            }).join("")}

        </div>

        ${deployment.status === "TEST_COMPLETED" ? `

            <p class="form-hint">
                Integration test completed.
                Cloud deployment stages were not executed.
            </p>

        ` : ""}

        ${["FAILED", "CANCELLED"].includes(deployment.status) ? `

            <p class="form-hint text-red">
                ${escapeHtml(deployment.status)} —
                see the Jenkins console for the exact stage.
            </p>

        ` : ""}
    `;
}

function renderDeployments() {

    const filter = $("deployment-filter").value;

    const deployments = state.deployments.filter(d =>

        filter === "ALL" ||

        d.status === filter ||

        (filter === "ACTIVE" &&
            ACTIVE_DEPLOYMENTS.includes(d.status))
    );

    $("deployment-list").innerHTML = deployments.length

        ? deployments.map(deploymentCard).join("")

        : emptyState(
            "No matching deployments",
            "Trigger a deployment for an approved managed application.",
            "⇧"
        );
}

function deploymentCard(d) {

    return `
        <article class="record-card">

            <div class="card-header">

                <div>

                    <div class="record-id">
                        DEPLOYMENT / ${d.id}
                    </div>

                    <h3>
                        ${escapeHtml(d.applicationName)}
                    </h3>

                </div>

                ${statusBadge(d.status)}

            </div>

            <div class="record-meta">

                <span>
                    Branch: ${escapeHtml(d.branch)}
                </span>

                <span>
                    Build: ${escapeHtml(d.buildId)}
                </span>

                <span>
                    Queue: ${escapeHtml(d.queueId)}
                </span>

                <span>
                    Created: ${formatDate(d.createdAt)}
                </span>

            </div>

            ${pipelineStages(d)}

            <p class="record-message">
                ${escapeHtml(d.message)}
            </p>

            <div class="card-actions">

                <button class="secondary-button"
                        data-action="inspect-deployment"
                        data-id="${d.id}">

                    Inspect deployment ↗

                </button>

                ${buildLink(d.buildId)}

            </div>

        </article>
    `;
}

function openDeployment(applicationId = null) {

    const eligible = state.applications.filter(app =>

        app.type === "MANAGED" &&

        app.name === "demoshop-managed" &&

        !state.deployments.some(d =>

            d.applicationId === app.id &&

            ACTIVE_DEPLOYMENTS.includes(d.status)
        )
    );

    if (!eligible.length) {

        toast(
            "No approved managed application is available for deployment.",
            "warning"
        );

        return;
    }

    $("deployment-application").innerHTML =

        eligible.map(app => `
            <option value="${app.id}">
                ${escapeHtml(app.name)}
            </option>
        `).join("");

    if (applicationId &&
        eligible.some(app => app.id === applicationId)) {

        $("deployment-application").value =
            applicationId;
    }

    $("deployment-error").hidden = true;

    $("deployment-dialog").showModal();
}

async function triggerDeployment(event) {

    event.preventDefault();

    const submit = event.currentTarget
        .querySelector('[type="submit"]');

    const errorBox = $("deployment-error");

    submit.disabled = true;

    submit.textContent = "Submitting to Jenkins...";

    errorBox.hidden = true;

    try {

        const deployment = await mutate(
            "/deployments",
            "POST",
            {
                applicationId: Number(
                    $("deployment-application").value
                )
            }
        );

        $("deployment-dialog").close();

        if (deployment.submissionStatus === "ACCEPTED") {

            toast(
                `Deployment #${deployment.id} accepted by Jenkins.`
            );

        } else {

            toast(
                `Submission status: ${deployment.submissionStatus}. ` +
                "Inspect the deployment before retrying.",
                "warning"
            );
        }

        await refreshAll();

        navigate("deployments");

    } catch (error) {

        errorBox.textContent =
            error.message +
            " Check existing deployments before retrying.";

        errorBox.hidden = false;

        await refreshAll();

    } finally {

        submit.disabled = false;

        submit.textContent = "Trigger Jenkins";
    }
}

function inspectDeployment(id) {

    const d = state.deployments.find(item => item.id === id);

    if (!d) return;

    openInspector(

        `Deployment #${d.id}`,

        statusBadge(d.status) +

        pipelineStages(d) +

        detailSection("Deployment identity",

            detailRow("Application", d.applicationName) +
            detailRow("Request UUID", d.requestId) +
            detailRow("Submission", d.submissionStatus) +
            detailRow("Queue ID", d.queueId) +
            detailRow("Jenkins build", d.buildId) +
            detailRow("Repository", d.repositoryUrl) +
            detailRow("Branch", d.branch) +
            detailRow("Commit", d.commitHash) +
            detailRow("Image", d.imageTag) +
            detailRow("Namespace", d.namespace) +
            detailRow("Service URL", d.serviceUrl)
        ) +

        detailSection("Execution details",

            detailRow("Created", formatDate(d.createdAt)) +
            detailRow("Started", formatDate(d.startedAt)) +
            detailRow("Completed", formatDate(d.completedAt)) +
            detailRow("Duration",
                formatDuration(d.startedAt, d.completedAt)) +
            detailRow("Message", d.message)
        ) +

        buildLink(d.buildId)
    );
}

/* =========================================
   INCIDENT MANAGEMENT
========================================= */

function incidentTimeline(incident) {

    const events = [

        {
            title: "Incident detected",
            date: incident.detectedAt,
            style: "danger"
        },

        {
            title: `${incident.failureCount} failure observation(s)`,
            date: incident.lastSeenAt,
            style: "warning"
        }
    ];

    if (incident.resolvedAt) {

        events.push({
            title: "Incident resolved",
            date: incident.resolvedAt,
            style: ""
        });
    }

    return `
        <div class="timeline">

            ${events.map(event => `

                <div class="timeline-item">

                    <span class="timeline-marker ${event.style}">
                    </span>

                    <div class="timeline-content">

                        <strong>
                            ${escapeHtml(event.title)}
                        </strong>

                        <p>
                            ${formatDate(event.date)}
                        </p>

                    </div>

                </div>

            `).join("")}

        </div>
    `;
}

function renderIncidents() {

    const filter = $("incident-filter").value;

    const severity = $("severity-filter").value;

    const incidents = state.incidents.filter(i =>

        (filter === "ALL" || i.status === filter) &&

        (severity === "ALL" || i.severity === severity)
    );

    $("incident-list").innerHTML = incidents.length

        ? incidents.map(incident => `

            <article class="record-card">

                <div class="card-header">

                    <div>

                        <div class="record-id">
                            INCIDENT / ${incident.id}
                        </div>

                        <h3>
                            ${escapeHtml(incident.title)}
                        </h3>

                    </div>

                    <div>
                        ${statusBadge(incident.severity)}
                        ${statusBadge(incident.status)}
                    </div>

                </div>

                <p class="record-message">
                    ${escapeHtml(incident.description)}
                </p>

                ${incidentTimeline(incident)}

                <div class="record-meta">

                    <span>
                        Failure count: ${incident.failureCount}
                    </span>

                    <span>
                        Detected duration:
                        ${formatDuration(
                            incident.detectedAt,
                            incident.resolvedAt
                        )}
                    </span>

                </div>

                <div class="card-actions">

                    <button class="secondary-button"
                            data-action="inspect-incident"
                            data-id="${incident.id}">

                        Investigate ↗

                    </button>

                </div>

            </article>

        `).join("")

        : emptyState(
            "No matching incidents",
            "Detected service interruptions will appear here."
        );
}

function inspectIncident(id) {

    const i = state.incidents.find(item => item.id === id);

    if (!i) return;

    const recoveries = state.recoveries.filter(
        r => r.incidentId === id
    );

    openInspector(

        `Incident #${i.id}`,

        statusBadge(i.status) +

        detailSection("Incident information",

            detailRow("Application", i.applicationName) +
            detailRow("Type", i.type) +
            detailRow("Severity", i.severity) +
            detailRow("Failure observations", i.failureCount) +
            detailRow("Description", i.description) +
            detailRow("Resolution", i.resolutionMessage)
        ) +

        detailSection("Incident timeline",
            incidentTimeline(i)
        ) +

        detailSection("Related recovery records",

            recoveries.length

                ? recoveries.map(r =>

                    detailRow(
                        r.action,
                        `${r.status} — Attempt ${r.attemptNumber}`
                    )

                ).join("")

                : '<p class="muted">No recovery action recorded.</p>'
        )
    );
}

/* =========================================
   RECOVERY HISTORY
========================================= */

function renderRecoveries() {

    $("recovery-list").innerHTML = state.recoveries.length

        ? state.recoveries.map(r => `

            <article class="record-card">

                <div class="card-header">

                    <div>

                        <div class="record-id">
                            RECOVERY / ${r.id}
                        </div>

                        <h3>
                            ${escapeHtml(r.applicationName)}
                        </h3>

                    </div>

                    ${statusBadge(r.status)}

                </div>

                <div class="record-meta">

                    <span>
                        Action: ${escapeHtml(r.action)}
                    </span>

                    <span>
                        Attempt: ${r.attemptNumber}
                    </span>

                    <span>
                        Namespace: ${escapeHtml(r.namespace)}
                    </span>

                </div>

                <p class="record-message">
                    ${escapeHtml(r.outcome)}
                </p>

                <p class="${r.healthVerified
                    ? "text-green"
                    : "text-amber"}">

                    ${r.healthVerified

                        ? "✓ Health verification reported"

                        : "Health recovery not verified"}

                </p>

                <div class="card-actions">

                    <button class="secondary-button"
                            data-action="inspect-recovery"
                            data-id="${r.id}">

                        Inspect recovery ↗

                    </button>

                </div>

            </article>

        `).join("")

        : emptyState(
            "No recovery events recorded",
            "Authenticated events from the Kubernetes recovery engine will appear here.",
            "↻"
        );
}

function inspectRecovery(id) {

    const r = state.recoveries.find(item => item.id === id);

    if (!r) return;

    openInspector(

        `Recovery #${r.id}`,

        statusBadge(r.status) +

        detailSection("Recovery information",

            detailRow("Application", r.applicationName) +
            detailRow("Event ID", r.eventId) +
            detailRow("Recovery ID", r.recoveryId) +
            detailRow("Incident ID", r.incidentId) +
            detailRow("Action", r.action) +
            detailRow("Attempt", r.attemptNumber) +
            detailRow("Namespace", r.namespace) +
            detailRow("Details", r.details) +
            detailRow("Outcome", r.outcome) +
            detailRow("Health verified", r.healthVerified) +
            detailRow("Completed", formatDate(r.completedAt))
        )
    );
}

/* =========================================
   CONTAINER SECURITY SCANS
========================================= */

function vulnerabilityChart(scan) {

    const counts = [

        ["Critical", scan.criticalCount, "#f08080"],
        ["High", scan.highCount, "#e9b96e"],
        ["Medium", scan.mediumCount, "#d3c179"],
        ["Low", scan.lowCount, "#83dca0"],
        ["Unknown", scan.unknownCount, "#687567"]
    ];

    const total = counts.reduce(
        (sum, entry) => sum + (entry[1] ?? 0),
        0
    );

    return `

        <div class="vulnerability-grid">

            ${counts.map(([label, count]) => `

                <div class="vulnerability-item ${label.toLowerCase()}">

                    <strong>${escapeHtml(count)}</strong>

                    <small>${label}</small>

                </div>

            `).join("")}

        </div>

        ${total > 0 ? `

            <div class="vulnerability-bar">

                ${counts.map(([label, count, color]) => `

                    <span
                        title="${label}: ${count ?? "Not reported"}"
                        style="width:${(count ?? 0) / total * 100}%;
                               background:${color}">
                    </span>

                `).join("")}

            </div>

        ` : ""}

        <p class="form-hint">
            — indicates a severity count not reported by the scanner.
        </p>
    `;
}

function renderSecurity() {

    $("security-list").innerHTML = state.security.length

        ? state.security.map(scan => `

            <article class="record-card">

                <div class="card-header">

                    <div>

                        <div class="record-id">
                            SCAN / ${scan.id}
                        </div>

                        <h3>
                            ${escapeHtml(scan.applicationName)}
                        </h3>

                    </div>

                    ${statusBadge(scan.status)}

                </div>

                <p class="record-message mono">
                    ${escapeHtml(scan.imageTag)}
                </p>

                ${vulnerabilityChart(scan)}

                <div class="record-meta">

                    <span>
                        Scanner: ${escapeHtml(scan.scanner)}
                    </span>

                    <span>
                        Scanned: ${formatDate(scan.scannedAt)}
                    </span>

                </div>

                <div class="card-actions">

                    <button class="secondary-button"
                            data-action="inspect-scan"
                            data-id="${scan.id}">

                        Inspect scan ↗

                    </button>

                </div>

            </article>

        `).join("")

        : emptyState(
            "No security scans recorded",
            "Trivy results will appear after the actual CI/CD pipeline performs an image scan.",
            "⬡"
        );
}

function inspectScan(id) {

    const scan = state.security.find(item => item.id === id);

    if (!scan) return;

    openInspector(

        `Security scan #${scan.id}`,

        statusBadge(scan.status) +

        vulnerabilityChart(scan) +

        detailSection("Scan information",

            detailRow("Application", scan.applicationName) +
            detailRow("Deployment ID", scan.deploymentId) +
            detailRow("Scanner", scan.scanner) +
            detailRow("Scanner version", scan.scannerVersion) +
            detailRow("Image", scan.imageTag) +
            detailRow("Scanned", formatDate(scan.scannedAt)) +
            detailRow("Message", scan.message)
        )
    );
}

/* =========================================
   INSPECTION DRAWER
========================================= */

function openInspector(title, content) {

    $("inspection-title").textContent = title;

    $("inspection-content").innerHTML = content;

    $("inspection-dialog").showModal();
}

/* =========================================
   EVENT HANDLING
========================================= */

document.addEventListener("click", async event => {

    const button = event.target.closest("button");

    if (!button || button.disabled) return;

    if (button.dataset.page) {

        navigate(button.dataset.page);

        return;
    }

    if (button.dataset.close) {

        $(button.dataset.close)?.close();

        return;
    }

    if (button.dataset.node) {

        inspectNode(button.dataset.node);

        return;
    }

    if (button.dataset.checkInfo) {

        toast(button.dataset.checkInfo);

        return;
    }

    const id = Number(button.dataset.id);

    switch (button.dataset.action) {

        case "register":

            openRegistration();

            break;

        case "deploy":

            openDeployment(id || null);

            break;

        case "remove-app":

    button.disabled = true;

    try {

        await removeApplication(id);

    } finally {

        button.disabled = false;
    }

    break;

        case "inspect-app":

            await inspectApplication(id);

            break;

        case "toggle-recovery":

            button.disabled = true;

            try {
                await toggleRecovery(id);
            } finally {
                button.disabled = false;
            }

            break;

        case "toggle-monitoring":

            button.disabled = true;

            try {
                await toggleMonitoring(id);
            } finally {
                button.disabled = false;
            }

            break;

        case "inspect-deployment":

            inspectDeployment(id);

            break;

        case "inspect-incident":

            inspectIncident(id);

            break;

        case "inspect-recovery":

            inspectRecovery(id);

            break;

        case "inspect-scan":

            inspectScan(id);

            break;
    }
});

$("refresh-button").addEventListener(
    "click",
    () => refreshAll(true)
);

$("menu-toggle").addEventListener(
    "click",
    () => $("sidebar").classList.toggle("open")
);

$("application-search").addEventListener(
    "input",
    renderApplications
);

$("application-filter").addEventListener(
    "change",
    renderApplications
);

$("deployment-filter").addEventListener(
    "change",
    renderDeployments
);

$("incident-filter").addEventListener(
    "change",
    renderIncidents
);

$("severity-filter").addEventListener(
    "change",
    renderIncidents
);

$("app-type").addEventListener(
    "change",
    updateRegistrationFields
);

$("registration-form").addEventListener(
    "submit",
    registerApplication
);

$("deployment-form").addEventListener(
    "submit",
    triggerDeployment
);

window.addEventListener("hashchange", () => {

    navigate(location.hash.substring(1));
});

/* =========================================
   INITIALIZATION
========================================= */

navigate(location.hash.substring(1) || "overview");

refreshAll();

// Refresh operational data every five seconds.
// Prevent overlapping refresh requests.

setInterval(() => {

    if (!document.hidden) {
        refreshAll();
    }

}, 5000);
