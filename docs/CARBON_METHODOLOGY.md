# GREENPULSE Energy & Carbon Estimation Methodology (`GP-EST-v1.0`)

## 1. Scientific Integrity & Transparency Principles

GREENPULSE adheres to four strict reporting principles:
1. **No False Direct Measurement Claims**: CPU utilization, memory allocation, and runtime do **not** directly measure wall-plug electricity. GREENPULSE uses a transparent estimation model with documented assumptions.
2. **Explicit Classification**: Every API response, dashboard card, and report explicitly distinguishes:
   - **Measured**: CPU %, memory usage, memory limit, network/block I/O, runtime duration.
   - **Estimated**: Average power (W), electricity consumption (kWh), carbon emissions (gCO2e), and workload-normalized avoided emissions.
3. **No Double-Counting**: Power Usage Effectiveness (PUE) is applied at most once at the total compute power step, with `pue_applied` and `pue_factor` persisted on every record.
4. **Full Auditability**: Every `energy_estimates` and `carbon_estimates` database row stores `methodology_version` and `assumptions_json` containing the exact inputs and coefficients active at calculation time.

## 2. Mathematical Model

### Step 1: Estimated CPU Power (Watts)
$$P_{\text{cpu}} = N_{\text{vCPU}} \times \left( P_{\text{idle}} + (P_{\text{max}} - P_{\text{idle}}) \times \frac{\text{CPU\%}}{100} \right)$$

Default coefficients (`GP-EST-v1.0`, configurable in Settings):
- $P_{\text{idle}} = 1.15\text{ W/vCPU}$
- $P_{\text{max}} = 4.20\text{ W/vCPU}$

### Step 2: Estimated Memory Power (Watts)
$$P_{\text{mem}} = M_{\text{allocated (GB)}} \times C_{\text{mem}}$$

Default coefficient (aligned with Cloud Carbon Footprint / Green Software Foundation reference):
- $C_{\text{mem}} = 0.392\text{ W/GB}$

### Step 3: Total Estimated Average Power (Watts)
$$P_{\text{base}} = P_{\text{cpu}} + P_{\text{mem}}$$
$$P_{\text{total}} = \begin{cases} P_{\text{base}} \times \text{PUE} & \text{if PUE enabled} \\ P_{\text{base}} & \text{otherwise} \end{cases}$$

Default PUE: `1.58` (industry average datacenter PUE; configurable to `1.1–1.2` for hyperscale cloud or `1.0` to exclude facility overhead).

### Step 4: Estimated Electricity Consumption (kWh)
$$E_{\text{kWh}} = \frac{P_{\text{total}} \times t_{\text{hours}}}{1000}$$

### Step 5: Estimated Carbon Emissions ($\text{gCO}_2\text{e}$)
$$\text{CO}_2\text{e (g)} = E_{\text{kWh}} \times I_{\text{grid (gCO}_2\text{e/kWh)}}$$

## 3. Worked Verification Example (Validated in `CarbonCalculationEngineTests`)

- Inputs: `2 vCPUs`, `50% CPU`, `4 GB RAM`, `3600s (1.0 hr)`, `PUE = 1.58`, `Grid Intensity = 500 gCO2e/kWh`
- $P_{\text{cpu}} = 2 \times (1.15 + 3.05 \times 0.5) = 5.35\text{ W}$
- $P_{\text{mem}} = 4 \times 0.392 = 1.568\text{ W}$
- $P_{\text{base}} = 6.918\text{ W}$
- $P_{\text{total}} = 6.918 \times 1.58 = 10.93044\text{ W}$
- $E_{\text{kWh}} = 10.93044 \times 1.0 / 1000 = 0.010930\text{ kWh}$
- $\text{CO}_2\text{e} = 0.01093044 \times 500 = 5.4652\text{ gCO}_2\text{e}$

## 4. Workload-Normalized Avoided Emissions

When an approved optimization is executed, GREENPULSE computes before-and-after estimates over a comparable workload duration (`30 days`) scaled by `workload_normalization_factor`. Results are explicitly reported as **Estimated Avoided Emissions (Workload-Normalized)** rather than verified utility meter reductions.
