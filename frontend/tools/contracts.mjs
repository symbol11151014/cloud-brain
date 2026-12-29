import { readFileSync, writeFileSync, mkdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, resolve } from 'node:path'
import assert from 'node:assert/strict'
import SwaggerParser from '@apidevtools/swagger-parser'
import Ajv from 'ajv'
import addFormats from 'ajv-formats'
import openapiTS, { astToString } from 'openapi-typescript'

const root = fileURLToPath(new URL('../../', import.meta.url))
const check = process.argv.includes('--check')
const load = path => readFileSync(resolve(root, path), 'utf8').replaceAll('\r\n', '\n')
function emit(path, value) {
  value = value.trimEnd() + '\n'
  if (check) return assert(load(path) === value, '契约产物已过期 ' + path)
  mkdirSync(dirname(resolve(root, path)), { recursive: true })
  writeFileSync(resolve(root, path), value)
}

const spec = JSON.parse(load('docs/apifox/cloud-hospital.openapi.json'))
assert(!JSON.stringify(spec).includes('undefined'), '接口存在未定义值')
const api = await SwaggerParser.validate(structuredClone(spec))
const ajv = new Ajv({ strict: false })
addFormats(ajv)
const acceptsBooking = ajv.compile(api.paths['/triage/registrations'].post.requestBody.content['application/json'].schema)
const direct = { scheduleId: '401', confirmed: true }
assert(acceptsBooking(direct), '直接挂号应允许省略 sessionId')
assert(acceptsBooking({ ...direct, sessionId: '701' }), '导诊挂号应接受会话编号')
for (const sessionId of [null, '', '0']) {
  assert(!acceptsBooking({ ...direct, sessionId }), '无效会话编号不得视为直接挂号')
}
assert(!acceptsBooking({ confirmed: true }), '挂号必须选择排班')
assert(!acceptsBooking({ scheduleId: '401' }), '挂号不得省略确认')
assert(!acceptsBooking({ ...direct, confirmed: false }), '未确认不得挂号')

const summary = api.paths['/triage/encounters/{id}/summary'].get.responses
assert(summary[200].content['application/json'].schema.required.includes('data'))
assert(summary[204] && !('content' in summary[204]), '无摘要必须返回 204 且无响应体')
assert.equal(summary[404].content['application/json'].example.code, 10004)
const ids = new Set()
const groups = spec.tags.map(() => [])
const pretty = x => '\n```json\n' + JSON.stringify(x, null, 2) + '\n```\n'
const tail = ref => ref.split('/').at(-1)
const schemaName = schema => schema.$ref ? tail(schema.$ref) :
  schema.allOf ? tail(schema.allOf[0].$ref) :
  schema.items ? schemaName(schema.items) + '[]' : schema.format || schema.type
function example(content, label) {
  const { schema, example } = content['application/json']
  const validate = ajv.compile(schema)
  assert(validate(example), label + ' ' + ajv.errorsText(validate.errors))
  return example
}

for (const [path, methods] of Object.entries(api.paths)) {
  for (const [method, op] of Object.entries(methods)) {
    const id = op.operationId
    assert(id && !ids.has(id), id)
    ids.add(id)
    const i = spec.tags.findIndex(t => t.name === op.tags[0])
    const raw = spec.paths[path][method]
    for (const param of op.parameters) {
      if (param.schema.example !== undefined) {
        assert(ajv.validate(param.schema, param.schema.example), id + ' 参数 ' + param.name)
      }
    }
    const body = op.requestBody && example(op.requestBody.content, id)
    const success = example(op.responses[200].content, id)
    const errors = Object.entries(op.responses).filter(([code]) => code !== '200' && code !== '204')
      .map(([code, r]) => code + ' / ' + example(r.content, id).code + ' ' + r.description)
    const params = op.parameters.map(p => [p.in, p.name, schemaName(p.schema), p.required ? '必填' : '可选', p.description].join(' | '))
    const table = params.length ? '| 位置 | 参数 | 类型 | 约束 | 说明 |\n|---|---|---|---|---|\n| ' + params.join(' |\n| ') + ' |' : '无路径、查询及额外请求头参数。'
    const bodyName = body && schemaName(raw.requestBody.content['application/json'].schema)
    const data = raw.responses[200].content['application/json'].schema.properties.data
    const result = data.properties?.records ? 'PageResult<' + schemaName(data.properties.records.items) + '>' : schemaName(data)
    groups[i].push(`## ${op.summary} · ${id}

**${method.toUpperCase()} ${path}**

${op.description}。

${table}

${body ? '**请求体 ' + bodyName + '**\n' + pretty(body) : '无请求体。'}

**成功响应 · ApiResponse&lt;${result.replace('<','&lt;').replace('>','&gt;')}&gt;**
${pretty(success)}${op.responses[204] ? '\n**204 No Content**　' + op.responses[204].description + '。\n' : ''}
**异常**　${errors.join('，')}。
`)
  }
}

assert.deepEqual(groups.map(g => g.length), [11, 10, 11, 11])
const files = ['公共接口文档', 'AI导诊接口文档', '处方助手接口文档', '病历助手接口文档']
groups.forEach((group, i) => {
  const num = String(i + 6).padStart(2, '0')
  emit('docs/api/' + num + '-' + files[i] + '.md', `# ${files[i]}

由 OpenAPI 自动生成，共 ${group.length} 项。维护方为第${['一','一','二','三'][i]}组。调用方见各项角色，“双方”指医生和患者。内部调用见 [跨模块规范](10-跨模块调用规范.md)。

基础路径为 \`/api/v1\`。除登录外均需 \`Authorization: Bearer <token>\`。请求和响应使用 JSON。字段必填性、枚举与约束见[模型字典](../architecture/04-公共数据模型规范.md)。列表页从 1 开始，每页默认 20 条，最多 100 条。示例分别展示单个请求，不能作为连续状态数据使用。

错误响应示例
${pretty(api.components.responses.Error400.content['application/json'].example)}
${group.join('\n')}`)
})
const shared = 'backend/src/main/java/com/neuedu/cloudhospital/shared/'
const ts = 'frontend/src/types/shared/'
const schemas = spec.components.schemas
const types = []
let dict = '# 公共数据模型规范与 HTTP 字段字典\n\n由 OpenAPI 生成。仅 DTO 后缀模型及公共枚举在 Java 层共享。其他模型只约束 HTTP 报文。可选字段缺失时省略，不发送 null。缺少过敏史表示未知，空数组表示已核实无过敏。ID 用十进制正整数字符串，最大为 Long.MAX_VALUE。日期为 YYYY-MM-DD，时间必须含偏移。数量用十进制字符串。\n\n'
function javaType(p) {
  if (p.items) return 'java.util.List<' + javaType(p.items) + '>'
  if (p.allOf) return (schemaName(p).endsWith('DTO') ? '' : 'com.neuedu.cloudhospital.shared.enums.') + schemaName(p)
  if (p.$ref) return schemaName(p)
  if (p.pattern?.startsWith('^[1-9]')) return 'Long'
  if (p.pattern) return 'java.math.BigDecimal'
  return ({date:'java.time.LocalDate','date-time':'java.time.OffsetDateTime',int32:'Integer'})[p.format] || 'String'
}
for (const [name, model] of Object.entries(schemas)) {
  dict += '## ' + name + ' · ' + (model.description || '异常响应') + '\n\n'
  if (model.enum) {
    dict += model.enum.join(' / ') + '\n\n'
    if (!['DrugRisk','WorkflowStatus'].includes(name)) {
      emit(shared + 'enums/' + name + '.java', `package com.neuedu.cloudhospital.shared.enums;

// 由 OpenAPI 生成，修改契约后运行 pnpm contracts
public enum ${name} { ${model.enum.join(', ')} }`)
    }
  } else {
    dict += '| 字段 | 类型 | 必填 | 含义 | 限制 |\n|---|---|---|---|---|\n'
    const fields = []
    for (const [k, p] of Object.entries(model.properties)) {
      const required = model.required.includes(k)
      const rule = p.enum?.join('/') || p.pattern || (p.minItems ? '至少一项' : p.minLength ? '非空' : p.minimum === 1 ? '正整数' : p.minimum === 0 ? '非负' : p.nullable ? '允许 null' : '—')
      dict += `| ${k} | ${schemaName(p)} | ${required ? '是' : '否'} | ${p.description || k} | ${rule} |\n`
      const type = javaType(p)
      const constraints = []
      if (required) constraints.push(p.minItems ? 'NotEmpty' : type === 'String' ? 'NotBlank' : 'NotNull')
      if (type === 'Long') constraints.push('Positive')
      if (type === 'Integer') constraints.push(p.minimum === 1 ? 'Positive' : 'PositiveOrZero')
      if (type === 'java.math.BigDecimal') constraints.push('Positive', 'Digits(integer = 9, fraction = 3)')
      if (p.items && javaType(p.items).endsWith('DTO')) constraints.push('Valid')
      const annotations = constraints.map(a => a === 'Valid' ? '@jakarta.validation.Valid ' : '@jakarta.validation.constraints.' + a + ' ').join('')
      fields.push('        /** ' + p.description + ' */\n        ' + annotations + type + ' ' + k)
    }
    dict += model.anyOf ? '\nintent 与 ruleCode 至少提供一个。\n\n' : '\n'
    if (!name.endsWith('DTO')) continue
    emit(shared + 'dto/' + name + '.java', `package com.neuedu.cloudhospital.shared.dto;

/** ${model.description}。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record ${name}(
${fields.join(',\n')}
) {}`)
  }
  types.push(`export type ${name} = components['schemas']['${name}']`)
}
emit('docs/architecture/04-公共数据模型规范.md', dict)
emit(ts + 'models.ts', "import type { components } from './openapi'\n\n" + types.join('\n'))
emit(ts + 'openapi.ts', '// Generated from OpenAPI.\n' + astToString(await openapiTS(structuredClone(spec))))
console.log('通过 · ' + ids.size + ' 个操作，' + Object.keys(schemas).length + ' 个模型，所有请求与响应示例均已校验')
