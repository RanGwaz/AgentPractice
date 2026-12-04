import { useState } from 'react'

const workflowSteps = [
  { title: '点位设计', description: '描述场景与指标' },
  { title: '日志预览', description: '生成事件样例' },
  { title: '确认入库', description: '校验并脱敏' },
  { title: '指标结果', description: '查看计算结果' },
]

const designSections = [
  { key: 'businessPurpose', label: '业务目的' },
  { key: 'triggerCondition', label: '触发条件' },
  { key: 'triggerTiming', label: '触发时机' },
  { key: 'reportingFrequency', label: '上报频率' },
  { key: 'reportingChannel', label: '上报渠道' },
  { key: 'eventParameters', label: '事件字段' },
  { key: 'privacyRequirements', label: '隐私处理' },
  { key: 'relatedMetrics', label: '关联指标' },
]

const propertyLabels = {
  vin: '车辆 VIN',
  vehicleVin: '车辆 VIN',
  licensePlate: '车牌号',
  mobile: '用户手机号',
  phone: '用户手机号',
  tspAccountId: 'TSP 账号',
  chargeMode: '充电模式',
  chargeResult: '充电结果',
  chargedEnergyKwh: '充入电量（kWh）',
  durationMinutes: '充电时长（分钟）',
}

function formatTime(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value || '时间待确认'
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

function DesignPreview({ design }) {
  if (!design) return null
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">点位设计</span>
        <h3>{design.eventName || '事件设计'}</h3>
      </div>
      <span className="event-code">{design.eventCode}</span>
    </div>
    <div className="design-grid">
      {designSections.map((item) => <article className="design-item" key={item.key}>
        <h4>{item.label}</h4>
        <p>{design[item.key] || '待确认'}</p>
      </article>)}
    </div>
  </section>
}

function LogPreview({ logs, design }) {
  if (!logs?.length) return null
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">日志预览</span>
        <h3>{logs.length} 条事件日志</h3>
      </div>
      <span className="event-code">{design?.eventCode}</span>
    </div>
    <div className="log-list">
      {logs.map((log, index) => <article className="log-card" key={log.logId || index}>
        <div className="log-heading">
          <span className="log-index">{String(index + 1).padStart(2, '0')}</span>
          <div className="log-title">
            <strong>{design?.eventName || log.eventName}</strong>
            <span>{formatTime(log.eventTime)}</span>
          </div>
          <span className="log-id">{log.logId}</span>
        </div>
        <dl className="property-grid">
          {Object.entries(log.properties || {}).map(([key, value]) => <div className="property-item" key={key}>
            <dt>{propertyLabels[key] || key}</dt>
            <dd>{value == null || value === '' ? '—' : String(value)}</dd>
          </div>)}
        </dl>
      </article>)}
    </div>
  </section>
}

function IngestionSummary({ result }) {
  if (!result) return null
  const counts = [
    { label: '已接收', value: result.receivedCount },
    { label: '已入库', value: result.storedCount },
    { label: '重复忽略', value: result.duplicateCount },
    { label: '未通过', value: result.rejectedCount },
  ]
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">入库结果</span>
        <h3>{result.storedCount} 条日志已保存</h3>
      </div>
    </div>
    <div className="count-grid">
      {counts.map((item) => <div className="count-card" key={item.label}>
        <span>{item.label}</span>
        <strong>{item.value}</strong>
      </div>)}
    </div>
    {result.results?.length > 0 && <ul className="status-list">
      {result.results.map((item) => <li key={`${item.logId}-${item.state}`}>
        <span className={item.state === '已入库' ? 'status-dot success' : 'status-dot'} />
        <span>{item.logId}</span>
        <strong>{item.state}</strong>
      </li>)}
    </ul>}
  </section>
}

function MetricResults({ result }) {
  if (!result) return null
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">计算完成</span>
        <h3>{result.metricCount} 项指标</h3>
      </div>
    </div>
    <div className="metric-grid">
      {result.results?.map((item) => <article className={`metric-card ${item.state === '成功' ? 'is-success' : ''}`} key={`${item.metricName}-${item.operation}`}>
        <span className="metric-state">{item.state}</span>
        <h4>{item.metricName}</h4>
        <strong className="metric-value">{item.value}</strong>
        <span className="metric-detail">匹配 {item.matchedEventCount} 条事件 · {item.operation}</span>
      </article>)}
    </div>
  </section>
}

export default function App() {
  const [activeStep, setActiveStep] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [sceneDescription, setSceneDescription] = useState('')
  const [metricRequirements, setMetricRequirements] = useState('')
  const [dataDictionary, setDataDictionary] = useState('')
  const [eventScript, setEventScript] = useState('')
  const [designResult, setDesignResult] = useState(null)
  const [translationResult, setTranslationResult] = useState(null)
  const [ingestionResult, setIngestionResult] = useState(null)
  const [metricResult, setMetricResult] = useState(null)

  async function request(path, body) {
    setBusy(true)
    setError('')
    try {
      const response = await fetch(`/api/v1/tracking/${path}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      })
      const result = await response.json().catch(() => ({}))
      if (!response.ok) throw new Error(result.message || `请求失败（${response.status}）`)
      return result
    } catch (requestError) {
      setError(requestError.message || '请求失败，请确认服务已启动。')
      return null
    } finally {
      setBusy(false)
    }
  }

  async function submitDesign(event) {
    event.preventDefault()
    const result = await request('design', { sceneDescription, metricRequirements, dataDictionary })
    if (!result) return
    setDesignResult(result)
    setTranslationResult(null)
    setIngestionResult(null)
    setMetricResult(null)
  }

  async function submitTranslation(event) {
    event.preventDefault()
    const result = await request('translate', { eventScript, eventDesign: designResult.eventDesign })
    if (!result) return
    setTranslationResult(result)
    setIngestionResult(null)
    setMetricResult(null)
  }

  async function submitIngestion() {
    const eventLogs = translationResult?.eventLogs || []
    const result = await request('logs', { eventLogs })
    if (!result) return
    setIngestionResult(result)
    setMetricResult(null)
  }

  async function submitMetrics(event) {
    event.preventDefault()
    const eventDesign = designResult.eventDesign
    const availableFields = [...new Set((translationResult?.eventLogs || []).flatMap((log) => Object.keys(log.properties || {})))]
    const result = await request('metrics', {
      metricRequirements,
      eventCode: eventDesign.eventCode,
      availableFields,
      logIds: (translationResult?.eventLogs || []).map((log) => log.logId),
    })
    if (result) setMetricResult(result)
  }

  function resetWorkflow() {
    setActiveStep(0)
    setError('')
    setSceneDescription('')
    setMetricRequirements('')
    setDataDictionary('')
    setEventScript('')
    setDesignResult(null)
    setTranslationResult(null)
    setIngestionResult(null)
    setMetricResult(null)
  }

  function editDesignInput(setter, value) {
    setter(value)
    setActiveStep(0)
    setDesignResult(null)
    setTranslationResult(null)
    setIngestionResult(null)
    setMetricResult(null)
  }

  function canOpenStep(index) {
    if (index === 0) return true
    if (index === 1) return Boolean(designResult)
    if (index === 2) return Boolean(translationResult)
    return Boolean(ingestionResult)
  }

  return <div className="app-shell">
    <header className="topbar">
      <a className="brand" href="#top">埋点设计工作台</a>
      <button className="reset-button" onClick={resetWorkflow} type="button">新建流程</button>
    </header>
    <main className="workspace" id="top">
      <div className="page-heading">
        <div>
          <span className="eyebrow">EVENT WORKFLOW</span>
          <h1>从业务场景到指标结果</h1>
        </div>
        <span className="step-counter">步骤 {activeStep + 1} / 4</span>
      </div>
      <nav className="stepper" aria-label="埋点处理步骤">
        {workflowSteps.map((step, index) => <button className={`stepper-item ${activeStep === index ? 'active' : ''} ${index < activeStep ? 'complete' : ''}`} disabled={!canOpenStep(index)} onClick={() => { setActiveStep(index); setError('') }} key={step.title} type="button">
          <span className="step-number">{index < activeStep ? '✓' : index + 1}</span>
          <span className="step-copy"><strong>{step.title}</strong><small>{step.description}</small></span>
        </button>)}
      </nav>
      <section className="work-card">
        {activeStep === 0 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 1 步</span><h2>描述要采集的业务事件</h2></div>
          </div>
          <form onSubmit={submitDesign}>
            <label>业务场景<textarea required value={sceneDescription} onChange={(event) => editDesignInput(setSceneDescription, event.target.value)} placeholder="说明什么动作会发生、何时上报、需要记录哪些车辆或用户字段" /></label>
            <label>需要查看的指标<textarea required value={metricRequirements} onChange={(event) => editDesignInput(setMetricRequirements, event.target.value)} placeholder="例如：事件次数、数值总和、平均时长" /></label>
            <label>字段说明 <span>可选</span><textarea value={dataDictionary} onChange={(event) => editDesignInput(setDataDictionary, event.target.value)} placeholder="字段名、类型、业务含义和单位" /></label>
            <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在生成…' : '生成点位设计'}</button></div>
          </form>
          {designResult && <>
            <DesignPreview design={designResult.eventDesign} />
            <div className="result-note">{designResult.complete ? '设计字段齐全' : `还有 ${designResult.missingFields?.length || 0} 项需要确认`}</div>
            <div className="form-actions"><button className="primary-button" disabled={!designResult.complete} onClick={() => setActiveStep(1)} type="button">继续：生成日志</button></div>
          </>}
        </>}
        {activeStep === 1 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 2 步</span><h2>把事件脚本整理成日志</h2></div>
          </div>
          <div className="context-card"><span>当前事件</span><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div>
          <form onSubmit={submitTranslation}>
            <label>事件脚本<textarea required value={eventScript} onChange={(event) => { setEventScript(event.target.value); setTranslationResult(null); setIngestionResult(null); setMetricResult(null) }} placeholder="描述事件发生时拿到的字段和值。模型会按点位设计整理日志，敏感值在预览中保持明文。" /></label>
            <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在整理…' : '生成日志预览'}</button></div>
          </form>
          {translationResult && <>
            <LogPreview logs={translationResult.eventLogs} design={designResult.eventDesign} />
            <div className="notice-card">预览保留脚本提供的业务值。确认入库后，系统会按规则脱敏敏感字段。</div>
            <div className="form-actions"><button className="primary-button" onClick={() => setActiveStep(2)} type="button">继续：确认入库</button></div>
          </>}
        </>}
        {activeStep === 2 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 3 步</span><h2>确认日志并入库</h2></div>
          </div>
          <div className="ingest-intro"><strong>{translationResult.eventLogs.length} 条日志</strong><span>提交后将校验格式、去重、脱敏并写入本地数据库。</span></div>
          <LogPreview logs={translationResult.eventLogs} design={designResult.eventDesign} />
          <div className="form-actions"><button className="primary-button" disabled={busy || translationResult.eventLogs.length === 0} onClick={submitIngestion} type="button">{busy ? '正在处理…' : '脱敏并入库'}</button></div>
          <IngestionSummary result={ingestionResult} />
          {ingestionResult && ingestionResult.rejectedCount === 0 && <div className="form-actions"><button className="primary-button" onClick={() => setActiveStep(3)} type="button">继续：计算指标</button></div>}
        </>}
        {activeStep === 3 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 4 步</span><h2>计算并查看业务指标</h2></div>
          </div>
          <div className="context-card"><span>计算范围</span><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div>
          <form onSubmit={submitMetrics}>
            <label>指标需求<textarea required value={metricRequirements} onChange={(event) => setMetricRequirements(event.target.value)} placeholder="描述要计算的事件数、总和或平均值" /></label>
            <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在计算…' : '计算指标'}</button></div>
          </form>
          <MetricResults result={metricResult} />
        </>}
        {error && <div className="error-banner" role="alert">{error}</div>}
      </section>
      <footer className="workspace-footer">日志明文只用于当前预览；确认入库时由服务端脱敏。</footer>
    </main>
  </div>
}
