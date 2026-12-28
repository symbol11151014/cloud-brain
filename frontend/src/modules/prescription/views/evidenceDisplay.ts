import type {Trace, ReviewOutcome} from '../api/rx'

// Lack of local coverage is not a missing patient field or a confirmed risk.
const localCoverageGaps = new Set([
  '未覆盖该诊断',
  '缺少组合规则',
  '药品库不匹配',
  '无法唯一关联过敏记录',
  '用药记录未唯一匹配',
])

export function showEvidencePath(path:Trace['paths'][number]):boolean {
  return !(path.risk==='UNKNOWN' && localCoverageGaps.has(path.reason))
}

// Only the model's own findings may draw AI edges. The overall decision can be a local block.
export function reviewPaths(trace:Trace|undefined,review:ReviewOutcome|undefined,drugs:string[]){
  const paths=(trace?.paths??[]).filter(showEvidencePath)
  const model=review?.modelReview
  if(model?.decision==='WARNING' || model?.decision==='BLOCK'){
    for(const finding of model.findings){
      const names=finding.drugs.filter(name=>drugs.includes(name))
      if(names.length)paths.push({
        risk:model.decision,nodes:[names[0],'AI审核',names[1]??finding.reason],
        reason:finding.reason,source:'AI 复核',
      })
    }
  }
  return paths
}

export function displayRisk(trace?:Trace,review?:ReviewOutcome):Trace['risk']|undefined {
  if(trace?.risk==='BLOCK' || trace?.paths.some(p=>p.risk==='BLOCK'))return 'BLOCK'
  if(review)return review.decision
  const warnings=trace?.paths.filter(showEvidencePath)??[]
  if(warnings.some(p=>p.risk==='UNKNOWN'))return 'UNKNOWN'
  if(warnings.some(p=>p.risk==='WARNING'))return 'WARNING'
  return undefined
}
