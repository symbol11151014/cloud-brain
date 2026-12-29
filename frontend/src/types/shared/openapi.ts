// Generated from OpenAPI.
export interface paths {
    "/auth/login": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 登录
         * @description 公开｜账号通过验证后签发令牌
         */
        post: operations["login"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/auth/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 当前用户
         * @description 医生或患者｜仅返回本人及当前角色关联编号
         */
        get: operations["currentUser"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/patients/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 患者资料
         * @description 医生或患者｜本人或存在接诊关系的医生
         */
        get: operations["patientDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/departments": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 科室列表
         * @description 医生或患者｜查询可用科室
         */
        get: operations["listDepartments"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/doctors": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 医生列表
         * @description 医生或患者｜按科室筛选
         */
        get: operations["listDoctors"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/doctors/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 医生详情
         * @description 医生或患者｜读取医生公开信息
         */
        get: operations["doctorDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/schedules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 排班与余号
         * @description 医生或患者｜按日期和科室检索，余号以挂号事务为准
         */
        get: operations["listSchedules"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/encounters": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 就诊列表
         * @description 医生或患者｜仅查询本人记录。医生候诊默认传当天日期；接诊中入口仅传 status=IN_PROGRESS，不传日期，保留跨天记录。患者历史默认不传日期。
         */
        get: operations["listEncounters"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/encounters/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 就诊详情
         * @description 医生或患者｜按就诊关系鉴权
         */
        get: operations["encounterDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/encounters/{id}/start": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 医生接诊
         * @description 医生｜仅上海时区出诊当天允许首次将 WAITING 转为 IN_PROGRESS，挂号同步为 CHECKED_IN。非当天首次接诊返回 409/10009，不影响原成功请求的幂等重放。跨天继续接诊使用原 encounterId，无需再次调用 start。
         */
        post: operations["startEncounter"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/encounters/{id}/complete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 完成就诊
         * @description 医生｜病历已归档且无未处理处方草稿，IN_PROGRESS转COMPLETED
         */
        post: operations["completeEncounter"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/sessions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 历史导诊
         * @description 患者｜仅本人会话，按创建时间、会话编号倒序。未生成摘要时省略 chiefComplaint。
         */
        get: operations["listSessions"];
        put?: never;
        /**
         * 创建问诊会话
         * @description 患者｜从登录身份读取患者编号
         */
        post: operations["createSession"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/sessions/{id}/messages": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 问诊历史
         * @description 患者｜按发送时间正序
         */
        get: operations["listMessages"];
        put?: never;
        /**
         * 智能问诊
         * @description 患者｜追加患者消息，同步返回模型追问或总结
         */
        post: operations["sendMessage"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/sessions/{id}/summary": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 信息提取
         * @description 患者｜汇总会话，缺少必要信息则继续追问
         */
        get: operations["sessionSummary"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/sessions/{id}/departments": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 推荐科室
         * @description 患者｜依据摘要推荐科室并解释原因
         */
        post: operations["recommendDepartments"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/sessions/{id}/doctors": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 推荐医生
         * @description 患者｜结合病情、日期和实际可用号源，无号返回空列表
         */
        post: operations["recommendDoctors"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/registrations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 智能挂号
         * @description 患者｜直接挂号省略 sessionId；导诊后挂号传入本人会话编号，校验失败不得转为直接挂号。患者确认后调用 createRegistration，原子扣号并生成 WAITING 就诊。相同 Idempotency-Key 和相同请求参数重试时返回同一 registrationId、encounterId 及挂号记录当前最新状态（如 CHECKED_IN），不额外保存或返回首次 BOOKED 快照；不重复扣号或创建记录。相同键用于不同请求内容返回 409/10009
         */
        post: operations["registerPatient"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/registrations/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 挂号详情
         * @description 患者｜仅限本人挂号
         */
        get: operations["registrationDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/triage/encounters/{id}/summary": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 就诊导诊摘要
         * @description 医生｜仅查询本人有权访问的就诊。200 返回本次导诊摘要，204 表示就诊存在但无摘要，404 表示就诊不存在
         */
        get: operations["encounterSummary"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/diagnosis-suggestions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 辅助诊断
         * @description 医生｜综合症状、体征和历史资料生成候选，不能直接确诊
         */
        post: operations["suggestDiagnosis"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/diagnoses": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 诊断列表
         * @description 医生｜查询本次已确认诊断
         */
        get: operations["listDiagnoses"];
        put?: never;
        /**
         * 确认诊断
         * @description 医生｜医生确认后存为CONFIRMED
         */
        post: operations["confirmDiagnosis"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/drugs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 药品查询
         * @description 医生｜由药品编码或名称匹配知识库
         */
        get: operations["searchDrugs"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/drug-recommendations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 推荐药品
         * @description 医生｜核对诊断、过敏及当前用药，返回候选及依据
         */
        post: operations["recommendDrugs"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/safety-checks": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 安全分析
         * @description 医生｜校验过敏、禁忌和相互作用，信息缺失返回UNKNOWN
         */
        post: operations["checkSafety"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/drafts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 个性化处方草稿
         * @description 医生｜结合病情和安全分析生成DRAFT，禁止自动确认
         */
        post: operations["draftPrescription"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 处方详情
         * @description 医生｜仅接诊医生可读
         */
        get: operations["prescriptionDetail"];
        /**
         * 编辑处方
         * @description 医生｜仅DRAFT可修改，版本递增，旧检查失效
         */
        put: operations["editPrescription"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions/{id}/confirm": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 审核保存处方
         * @description 医生｜重新检查须为PASS，调用savePrescription，DRAFT转CONFIRMED
         */
        post: operations["confirmPrescription"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/prescriptions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 处方列表
         * @description 医生｜病历组只使用CONFIRMED
         */
        get: operations["listPrescriptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/health-profiles/{patientId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 健康资料
         * @description 医生或患者｜本人或接诊医生查询，未知信息不可当作无过敏
         */
        get: operations["healthProfile"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/workflows": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 解析诊疗流程
         * @description 医生｜意图和规则至少一项，解析为允许的步骤，初态READY
         */
        post: operations["createWorkflow"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/workflows/{id}/execute": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 执行流程
         * @description 医生｜READY转RUNNING，终态SUCCEEDED或FAILED，禁止绕过审核
         */
        post: operations["executeWorkflow"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/workflows/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 流程详情
         * @description 医生｜查询进度及失败原因
         */
        get: operations["workflowDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/clinical-notes": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 生成诊疗记录
         * @description 医生｜流程成功后结合健康资料及已确认处方生成，无处方传空数组
         */
        post: operations["generateNote"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/extractions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 结构化提取
         * @description 医生｜从文本提取临床字段，缺必填内容返回422请医生补录
         */
        post: operations["extractRecord"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/drafts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 生成电子病历
         * @description 医生｜校验就诊及关联资料一致性，创建DRAFT
         */
        post: operations["draftRecord"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 病历详情
         * @description 医生或患者｜患者仅本人已归档，医生按接诊关系读取
         */
        get: operations["recordDetail"];
        /**
         * 编辑病历
         * @description 医生｜仅DRAFT允许编辑，校验版本后递增
         */
        put: operations["editRecord"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records/{id}/archive": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 审核归档
         * @description 医生｜核对处方快照和版本后调用archiveMedicalRecord，归档后只读
         */
        post: operations["archiveRecord"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/records": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * 历史病历
         * @description 医生或患者｜患者限本人已归档，接诊医生按授权读取
         */
        get: operations["listRecords"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        /**
         * @description 性别
         * @enum {string}
         */
        Gender: "MALE" | "FEMALE" | "UNKNOWN";
        /**
         * @description 就诊时段
         * @enum {string}
         */
        VisitSlot: "MORNING" | "AFTERNOON" | "EVENING";
        /**
         * @description 登录角色
         * @enum {string}
         */
        Role: "PATIENT" | "DOCTOR";
        /**
         * @description 挂号状态
         * @enum {string}
         */
        RegistrationStatus: "BOOKED" | "CHECKED_IN";
        /**
         * @description 就诊状态
         * @enum {string}
         */
        EncounterStatus: "WAITING" | "IN_PROGRESS" | "COMPLETED";
        /**
         * @description 诊断状态
         * @enum {string}
         */
        DiagnosisStatus: "CONFIRMED";
        /**
         * @description 处方状态
         * @enum {string}
         */
        PrescriptionStatus: "DRAFT" | "CONFIRMED";
        /**
         * @description 病历状态
         * @enum {string}
         */
        RecordStatus: "DRAFT" | "ARCHIVED";
        /**
         * @description 流程状态
         * @enum {string}
         */
        WorkflowStatus: "READY" | "RUNNING" | "SUCCEEDED" | "FAILED";
        /**
         * @description 风险等级
         * @enum {string}
         */
        DrugRisk: "UNKNOWN" | "BLOCK" | "WARNING" | "PASS";
        /** @description 患者 */
        PatientDTO: {
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 病历号
             * @example MR0001
             */
            medicalRecordNo: string;
            /**
             * @description 姓名
             * @example 演示患者
             */
            name: string;
            /** @description 性别 */
            gender: components["schemas"]["Gender"];
            /**
             * Format: date
             * @description 出生日期
             * @example 1998-03-12
             */
            birthDate: string;
        };
        /** @description 医生 */
        DoctorDTO: {
            /**
             * @description 医生编号
             * @example 201
             */
            doctorId: string;
            /**
             * @description 姓名
             * @example 演示医生
             */
            name: string;
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * @description 职称
             * @example 主治医师
             */
            title: string;
            /**
             * @description 擅长方向
             * @example 全科
             */
            specialty: string;
        };
        /** @description 科室 */
        DepartmentDTO: {
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * @description 科室编码
             * @example GP
             */
            code: string;
            /**
             * @description 科室名称
             * @example 全科门诊
             */
            name: string;
            /**
             * @description 简介
             * @example 综合门诊
             */
            description: string;
        };
        /** @description 排班 */
        ScheduleDTO: {
            /**
             * @description 排班编号
             * @example 401
             */
            scheduleId: string;
            /**
             * @description 医生编号
             * @example 201
             */
            doctorId: string;
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * Format: date
             * @description 出诊日期
             * @example 2027-01-05
             */
            visitDate: string;
            /** @description 时段 */
            timeSlot: components["schemas"]["VisitSlot"];
            /**
             * Format: int32
             * @description 剩余号源
             * @example 6
             */
            remainingQuota: number;
        };
        /** @description 挂号 */
        RegistrationDTO: {
            /**
             * @description 挂号编号
             * @example 501
             */
            registrationId: string;
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 排班编号
             * @example 401
             */
            scheduleId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 导诊会话编号，以挂号记录的数据库值为准；直接挂号时为空并省略此字段
             * @example 701
             */
            sessionId?: string;
            /** @description 挂号状态 */
            status: components["schemas"]["RegistrationStatus"];
        };
        /** @description 就诊 */
        EncounterDTO: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 接诊医生编号
             * @example 201
             */
            doctorId: string;
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * @description 挂号编号
             * @example 501
             */
            registrationId: string;
            /** @description 就诊状态 */
            status: components["schemas"]["EncounterStatus"];
        };
        /** @description 候诊及患者就诊历史列表项，提供必要展示信息，不包含完整患者档案 */
        EncounterQueueItemDTO: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 接诊医生编号
             * @example 201
             */
            doctorId: string;
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * @description 挂号编号
             * @example 501
             */
            registrationId: string;
            /**
             * @description 挂号时保存的患者姓名快照
             * @example 张某
             */
            patientName: string;
            /**
             * @description 挂号时保存的病历号快照
             * @example MR0001
             */
            medicalRecordNo: string;
            /**
             * Format: int32
             * @description 当前排班下的候诊号序
             * @example 1
             */
            queueNumber: number;
            /**
             * @description 科室名称
             * @example 全科门诊
             */
            departmentName: string;
            /**
             * Format: date
             * @description 出诊日期，用于展示；本契约暂不提供按日期筛选参数
             * @example 2027-01-05
             */
            visitDate: string;
            /** @description 出诊时段 */
            timeSlot: components["schemas"]["VisitSlot"];
            /** @description 就诊状态 */
            status: components["schemas"]["EncounterStatus"];
        };
        /** @description 导诊摘要 */
        TriageSummaryDTO: {
            /**
             * @description 挂号前省略的就诊编号
             * @example 601
             */
            encounterId?: string;
            /**
             * @description 主诉
             * @example 咳嗽两天
             */
            chiefComplaint: string;
            /** @description 症状 */
            symptoms: string[];
            /**
             * @description 持续时间
             * @example 两天
             */
            duration?: string;
            /**
             * @description 建议科室编号
             * @example 301
             */
            recommendedDepartmentId?: string;
        };
        /** @description 健康资料 */
        HealthProfileDTO: {
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 既往史
             * @example 患者自述无特殊病史
             */
            pastHistory?: string;
            /** @description 过敏史 */
            allergies?: string[];
            /** @description 当前用药 */
            currentMedications?: string[];
        };
        /** @description 体征 */
        VitalSignDTO: {
            /**
             * @description 项目
             * @example 体温
             */
            name: string;
            /**
             * @description 测量值
             * @example 36.5
             */
            value: string;
            /**
             * @description 计量单位
             * @example ℃
             */
            unit: string;
        };
        /** @description 临床信息 */
        ClinicalInfoDTO: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 主诉
             * @example 咳嗽两天
             */
            chiefComplaint: string;
            /**
             * @description 现病史
             * @example 干咳两天
             */
            presentIllness: string;
            /**
             * @description 现病治疗情况
             * @example 未治疗
             */
            treatmentHistory?: string;
            /**
             * @description 体格检查
             * @example 待补充
             */
            physicalExamination?: string;
            /** @description 体征列表 */
            vitalSigns?: components["schemas"]["VitalSignDTO"][];
        };
        /** @description 医生确认诊断 */
        DiagnosisDTO: {
            /**
             * @description 诊断编号
             * @example 801
             */
            diagnosisId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 诊断编码
             * @example DEMO01
             */
            diagnosisCode: string;
            /**
             * @description 诊断名称
             * @example 模拟诊断
             */
            diagnosisName: string;
            /** @description 确认状态 */
            status: components["schemas"]["DiagnosisStatus"];
        };
        /** @description 药品 */
        DrugDTO: {
            /**
             * @description 药品编号
             * @example 901
             */
            drugId: string;
            /**
             * @description 药品编码
             * @example TEST01
             */
            drugCode: string;
            /**
             * @description 药品名
             * @example 模拟药物乙
             */
            name: string;
            /**
             * @description 规格
             * @example 测试规格
             */
            specification: string;
            /**
             * @description 计量单位
             * @example 片
             */
            unit: string;
        };
        /** @description 处方明细 */
        PrescriptionItemDTO: {
            /**
             * @description 药品编号
             * @example 901
             */
            drugId: string;
            /**
             * @description 药品名
             * @example 模拟药物乙
             */
            drugName: string;
            /**
             * @description 单次用量含单位
             * @example 示例剂量
             */
            dosage: string;
            /**
             * @description 频次
             * @example 示例频次
             */
            frequency: string;
            /**
             * @description 给药途径
             * @example 示例途径
             */
            route: string;
            /**
             * @description 疗程
             * @example 示例疗程
             */
            duration: string;
            /**
             * @description 总量
             * @example 2.00
             */
            quantity: string;
            /**
             * @description 总量单位
             * @example 片
             */
            unit: string;
        };
        /** @description 处方 */
        PrescriptionDTO: {
            /**
             * @description 处方编号
             * @example 1001
             */
            prescriptionId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 医生编号
             * @example 201
             */
            doctorId: string;
            /**
             * @description 诊断编号
             * @example 801
             */
            diagnosisId: string;
            /** @description 处方状态 */
            status: components["schemas"]["PrescriptionStatus"];
            /** @description 处方明细 */
            items: components["schemas"]["PrescriptionItemDTO"][];
            /**
             * Format: int32
             * @description 修订号
             * @example 1
             */
            version: number;
            /**
             * Format: date-time
             * @description 确认时间
             * @example 2027-01-05T09:30:00+08:00
             */
            confirmedAt?: string;
        };
        /** @description 病历摘要 */
        MedicalRecordSummaryDTO: {
            /**
             * @description 病历编号
             * @example 1101
             */
            recordId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
            /**
             * @description 医生编号
             * @example 201
             */
            doctorId: string;
            /** @description 归档状态 */
            status: components["schemas"]["RecordStatus"];
            /**
             * Format: int32
             * @description 修订号
             * @example 1
             */
            version: number;
            /**
             * Format: date-time
             * @description 归档时间
             * @example 2027-01-05T10:00:00+08:00
             */
            archivedAt?: string;
        };
        /** @description 当前用户 */
        CurrentUserDTO: {
            /**
             * @description 账号编号
             * @example 1201
             */
            userId: string;
            /** @description 当前角色 */
            role: components["schemas"]["Role"];
            /**
             * @description 患者角色必填
             * @example 101
             */
            patientId?: string;
            /**
             * @description 医生角色必填
             * @example 201
             */
            doctorId?: string;
        };
        /** @description 登录请求 */
        LoginRequest: {
            /**
             * @description 用户名
             * @example demo_patient
             */
            username: string;
            /**
             * Format: password
             * @description 密码
             * @example demo-only
             */
            password: string;
        };
        /** @description 登录结果 */
        LoginResult: {
            /**
             * @description 示例令牌
             * @example mock-token
             */
            accessToken: string;
            /**
             * Format: int32
             * @description 有效秒数
             * @example 3600
             */
            expiresIn: number;
            /** @description 用户 */
            user: components["schemas"]["CurrentUserDTO"];
        };
        /** @description 历史导诊会话 */
        SessionHistoryItem: {
            /**
             * @description 会话编号
             * @example 701
             */
            sessionId: string;
            /**
             * Format: date-time
             * @description 会话创建时间
             * @example 2027-01-05T08:30:00+08:00
             */
            createdAt: string;
            /**
             * @description 会话状态
             * @example SUMMARIZED
             * @enum {string}
             */
            status: "COLLECTING" | "SUMMARIZED";
            /**
             * @description 摘要主诉预览
             * @example 咳嗽
             */
            chiefComplaint?: string;
        };
        /** @description 问诊会话 */
        SessionResult: {
            /**
             * @description 会话编号
             * @example 701
             */
            sessionId: string;
            /**
             * @description 患者编号
             * @example 101
             */
            patientId: string;
        };
        /** @description 患者消息 */
        MessageRequest: {
            /**
             * @description 消息正文
             * @example 我咳嗽两天了
             */
            content: string;
        };
        /** @description 会话消息 */
        MessageResult: {
            /**
             * @description 消息编号
             * @example 1501
             */
            messageId: string;
            /**
             * @description 会话编号
             * @example 701
             */
            sessionId: string;
            /**
             * @description 发送者
             * @example ASSISTANT
             * @enum {string}
             */
            sender: "PATIENT" | "ASSISTANT";
            /**
             * @description 消息正文
             * @example 还有其他不适吗
             */
            content: string;
            /**
             * Format: date-time
             * @description 发送时间
             * @example 2027-01-05T08:30:00+08:00
             */
            createdAt: string;
        };
        /** @description 医生筛选 */
        RecommendRequest: {
            /**
             * @description 科室编号
             * @example 301
             */
            departmentId: string;
            /**
             * Format: date
             * @description 就诊日期
             * @example 2027-01-05
             */
            visitDate: string;
        };
        /** @description 医生推荐 */
        DoctorMatch: {
            /** @description 医生 */
            doctor: components["schemas"]["DoctorDTO"];
            /** @description 排班 */
            schedule: components["schemas"]["ScheduleDTO"];
            /**
             * @description 推荐原因
             * @example 当日有号
             */
            reason: string;
        };
        /** @description 科室推荐 */
        DepartmentMatch: {
            /** @description 科室 */
            department: components["schemas"]["DepartmentDTO"];
            /**
             * @description 推荐原因
             * @example 根据问诊摘要匹配
             */
            reason: string;
        };
        /** @description 挂号确认 */
        BookingRequest: {
            /**
             * @description 导诊后挂号传本人会话编号，直接挂号省略此字段，不传 null 或空串
             * @example 701
             */
            sessionId?: string;
            /**
             * @description 排班编号
             * @example 401
             */
            scheduleId: string;
            /**
             * @description 患者确认
             * @example true
             * @enum {boolean}
             */
            confirmed: true;
        };
        /** @description 初步建议 */
        DiagnosisSuggestion: {
            /**
             * @description 候选编码
             * @example DEMO01
             */
            diagnosisCode?: string;
            /**
             * @description 候选诊断
             * @example 模拟诊断
             */
            diagnosisName: string;
            /**
             * @description 分析依据
             * @example 演示主诉与体征
             */
            reason: string;
        };
        /** @description 确认诊断 */
        DiagnosisRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 诊断编码
             * @example DEMO01
             */
            diagnosisCode: string;
            /**
             * @description 诊断名称
             * @example 模拟诊断
             */
            diagnosisName: string;
            /**
             * @description 医生确认
             * @example true
             * @enum {boolean}
             */
            confirmed: true;
        };
        /** @description 推荐请求 */
        DrugRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 已确认诊断编号
             * @example 801
             */
            diagnosisId: string;
        };
        /** @description 药品建议 */
        DrugMatch: {
            /** @description 候选药品 */
            drug: components["schemas"]["DrugDTO"];
            /**
             * @description 匹配依据
             * @example 模拟知识库条目
             */
            reason: string;
        };
        /** @description 待检查方案 */
        ItemsRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 诊断编号
             * @example 801
             */
            diagnosisId: string;
            /** @description 用药方案 */
            items: components["schemas"]["PrescriptionItemDTO"][];
        };
        /** @description 安全检查 */
        SafetyResult: {
            /** @description 风险 */
            risk: components["schemas"]["DrugRisk"];
            /** @description 过敏及相互作用提示 */
            findings: string[];
        };
        /** @description 处方修改 */
        EditPrescription: {
            /**
             * Format: int32
             * @description 当前版本
             * @example 1
             */
            version: number;
            /** @description 明细 */
            items: components["schemas"]["PrescriptionItemDTO"][];
        };
        /** @description 审核请求 */
        ConfirmRequest: {
            /**
             * Format: int32
             * @description 审核的版本
             * @example 1
             */
            version: number;
            /**
             * @description 医生确认
             * @example true
             * @enum {boolean}
             */
            confirmed: true;
        };
        /** @description 流程请求 */
        WorkflowRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 医生意图
             * @example 记录本次就诊
             */
            intent?: string;
            /**
             * @description 预设规则
             * @example STANDARD
             */
            ruleCode?: string;
        } | unknown | unknown;
        /** @description 诊疗流程 */
        WorkflowResult: {
            /**
             * @description 流程编号
             * @example 1301
             */
            workflowId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /** @description 执行步骤 */
            steps: string[];
            /** @description 状态 */
            status: components["schemas"]["WorkflowStatus"];
            /**
             * @description 失败原因
             * @example 资料缺失
             */
            failureReason?: string;
        };
        /** @description 诊疗记录生成 */
        NoteRequest: {
            /**
             * @description 流程编号
             * @example 1301
             */
            workflowId: string;
            /** @description 临床资料 */
            clinicalInfo: components["schemas"]["ClinicalInfoDTO"];
            /** @description 已确认处方编号列表 */
            prescriptionIds: string[];
        };
        /** @description 诊疗记录 */
        NoteResult: {
            /**
             * @description 诊疗记录编号
             * @example 1401
             */
            noteId: string;
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 诊疗记录
             * @example 模拟诊疗记录
             */
            content: string;
        };
        /** @description 提取请求 */
        ExtractionRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 原始诊疗文本
             * @example 患者咳嗽两天
             */
            text: string;
        };
        /** @description 生成病历 */
        RecordDraftRequest: {
            /**
             * @description 就诊编号
             * @example 601
             */
            encounterId: string;
            /**
             * @description 诊疗记录编号
             * @example 1401
             */
            noteId: string;
            /** @description 结构化资料 */
            clinicalInfo: components["schemas"]["ClinicalInfoDTO"];
            /** @description 确认诊断编号列表 */
            diagnosisIds: string[];
            /** @description 确认处方编号列表 */
            prescriptionIds: string[];
        };
        /** @description 病历详情 */
        RecordResult: {
            /** @description 摘要 */
            summary: components["schemas"]["MedicalRecordSummaryDTO"];
            /** @description 临床资料 */
            clinicalInfo: components["schemas"]["ClinicalInfoDTO"];
            /** @description 确认诊断 */
            diagnoses: components["schemas"]["DiagnosisDTO"][];
            /** @description 确认处方 */
            prescriptions: components["schemas"]["PrescriptionDTO"][];
            /**
             * @description 诊疗意见
             * @example 模拟诊疗意见
             */
            assessment: string;
        };
        /** @description 修改病历 */
        RecordEdit: {
            /**
             * Format: int32
             * @description 当前版本
             * @example 1
             */
            version: number;
            /** @description 更新的临床信息 */
            clinicalInfo: components["schemas"]["ClinicalInfoDTO"];
            /**
             * @description 诊疗意见
             * @example 模拟诊疗意见
             */
            assessment: string;
            /** @description 确认处方编号列表 */
            prescriptionIds: string[];
        };
        /** @description 异常响应 */
        ErrorResponse: {
            /**
             * Format: int32
             * @description 业务错误码
             * @example 10001
             */
            code: number;
            /**
             * @description 可展示信息
             * @example 请求参数错误
             */
            message: string;
            /**
             * @description 发生异常时固定为null
             * @example null
             * @enum {object|null}
             */
            data: never | null;
            /**
             * @description 追踪编号
             * @example test-trace-001
             */
            traceId: string;
        };
    };
    responses: {
        /** @description 请求参数错误 */
        Error400: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 10001,
                 *       "message": "请求参数错误",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 未登录或令牌过期 */
        Error401: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 20001,
                 *       "message": "未登录或令牌过期",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 无权访问该资源 */
        Error403: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 20003,
                 *       "message": "无权访问该资源",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 资源不存在 */
        Error404: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 10004,
                 *       "message": "资源不存在",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 状态、版本、号源或幂等冲突 */
        Error409: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 10009,
                 *       "message": "状态、版本、号源或幂等冲突",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 资料不完整或业务校验未通过 */
        Error422: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 10022,
                 *       "message": "资料不完整或业务校验未通过",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 模型或工具调用失败 */
        Error502: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 60002,
                 *       "message": "模型或工具调用失败",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
        /** @description 模型调用超时 */
        Error504: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                /**
                 * @example {
                 *       "code": 60004,
                 *       "message": "模型调用超时",
                 *       "data": null,
                 *       "traceId": "test-trace-001"
                 *     }
                 */
                "application/json": components["schemas"]["ErrorResponse"];
            };
        };
    };
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    login: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "username": "demo_patient",
                 *       "password": "demo-only"
                 *     }
                 */
                "application/json": components["schemas"]["LoginRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "accessToken": "mock-token",
                     *         "expiresIn": 3600,
                     *         "user": {
                     *           "userId": "1201",
                     *           "role": "PATIENT",
                     *           "patientId": "101"
                     *         }
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["LoginResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            /** @description 账号或密码错误 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 20002,
                     *       "message": "账号或密码错误",
                     *       "data": null,
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": components["schemas"]["ErrorResponse"];
                };
            };
        };
    };
    currentUser: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "userId": "1201",
                     *         "role": "PATIENT",
                     *         "patientId": "101"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["CurrentUserDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    patientDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 患者编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "patientId": "101",
                     *         "medicalRecordNo": "MR0001",
                     *         "name": "演示患者",
                     *         "gender": "MALE",
                     *         "birthDate": "1998-03-12"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["PatientDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    listDepartments: {
        parameters: {
            query?: {
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "departmentId": "301",
                     *             "code": "GP",
                     *             "name": "全科门诊",
                     *             "description": "综合门诊"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["DepartmentDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    listDoctors: {
        parameters: {
            query?: {
                /** @description 科室编号 */
                departmentId?: string;
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "doctorId": "201",
                     *             "name": "演示医生",
                     *             "departmentId": "301",
                     *             "title": "主治医师",
                     *             "specialty": "全科"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["DoctorDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    doctorDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 医生编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "doctorId": "201",
                     *         "name": "演示医生",
                     *         "departmentId": "301",
                     *         "title": "主治医师",
                     *         "specialty": "全科"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DoctorDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    listSchedules: {
        parameters: {
            query: {
                /** @description 就诊日期 */
                visitDate: string;
                /** @description 科室编号 */
                departmentId: string;
                /** @description 医生编号 */
                doctorId?: string;
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "scheduleId": "401",
                     *             "doctorId": "201",
                     *             "departmentId": "301",
                     *             "visitDate": "2027-01-05",
                     *             "timeSlot": "MORNING",
                     *             "remainingQuota": 6
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["ScheduleDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    listEncounters: {
        parameters: {
            query?: {
                /** @description 状态 */
                status?: components["schemas"]["EncounterStatus"];
                /** @description 出诊日期（Asia/Shanghai，yyyy-MM-dd），省略时不限日期。与状态同时过滤后分页并计算总数。 */
                visitDate?: string;
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "encounterId": "601",
                     *             "patientId": "101",
                     *             "doctorId": "201",
                     *             "departmentId": "301",
                     *             "registrationId": "501",
                     *             "patientName": "张某",
                     *             "medicalRecordNo": "MR0001",
                     *             "queueNumber": 1,
                     *             "departmentName": "全科门诊",
                     *             "visitDate": "2027-01-05",
                     *             "timeSlot": "MORNING",
                     *             "status": "WAITING"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["EncounterQueueItemDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    encounterDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 就诊编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "encounterId": "601",
                     *         "patientId": "101",
                     *         "doctorId": "201",
                     *         "departmentId": "301",
                     *         "registrationId": "501",
                     *         "status": "WAITING"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["EncounterDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    startEncounter: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用；区分大小写，不做自动归一化，仅允许 ASCII 字母、数字、下划线和连字符 */
                "Idempotency-Key": string;
            };
            path: {
                /** @description 就诊编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "encounterId": "601",
                     *         "patientId": "101",
                     *         "doctorId": "201",
                     *         "departmentId": "301",
                     *         "registrationId": "501",
                     *         "status": "IN_PROGRESS"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["EncounterDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    completeEncounter: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用；区分大小写，不做自动归一化，仅允许 ASCII 字母、数字、下划线和连字符 */
                "Idempotency-Key": string;
            };
            path: {
                /** @description 就诊编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "encounterId": "601",
                     *         "patientId": "101",
                     *         "doctorId": "201",
                     *         "departmentId": "301",
                     *         "registrationId": "501",
                     *         "status": "COMPLETED"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["EncounterDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    listSessions: {
        parameters: {
            query?: {
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "sessionId": "701",
                     *             "createdAt": "2027-01-05T08:30:00+08:00",
                     *             "status": "SUMMARIZED",
                     *             "chiefComplaint": "咳嗽"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["SessionHistoryItem"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    createSession: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "sessionId": "701",
                     *         "patientId": "101"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["SessionResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    listMessages: {
        parameters: {
            query?: {
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 问诊会话编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "messageId": "1501",
                     *             "sessionId": "701",
                     *             "sender": "ASSISTANT",
                     *             "content": "还有其他不适吗",
                     *             "createdAt": "2027-01-05T08:30:00+08:00"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["MessageResult"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    sendMessage: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 问诊会话编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "content": "我咳嗽两天了"
                 *     }
                 */
                "application/json": components["schemas"]["MessageRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "messageId": "1501",
                     *         "sessionId": "701",
                     *         "sender": "ASSISTANT",
                     *         "content": "还有其他不适吗",
                     *         "createdAt": "2027-01-05T08:30:00+08:00"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["MessageResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    sessionSummary: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 问诊会话编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "chiefComplaint": "咳嗽两天",
                     *         "symptoms": [
                     *           "咳嗽"
                     *         ],
                     *         "duration": "两天",
                     *         "recommendedDepartmentId": "301"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["TriageSummaryDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    recommendDepartments: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 问诊会话编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": [
                     *         {
                     *           "department": {
                     *             "departmentId": "301",
                     *             "code": "GP",
                     *             "name": "全科门诊",
                     *             "description": "综合门诊"
                     *           },
                     *           "reason": "根据问诊摘要匹配"
                     *         }
                     *       ],
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DepartmentMatch"][];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    recommendDoctors: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 问诊会话编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "departmentId": "301",
                 *       "visitDate": "2027-01-05"
                 *     }
                 */
                "application/json": components["schemas"]["RecommendRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": [
                     *         {
                     *           "doctor": {
                     *             "doctorId": "201",
                     *             "name": "演示医生",
                     *             "departmentId": "301",
                     *             "title": "主治医师",
                     *             "specialty": "全科"
                     *           },
                     *           "schedule": {
                     *             "scheduleId": "401",
                     *             "doctorId": "201",
                     *             "departmentId": "301",
                     *             "visitDate": "2027-01-05",
                     *             "timeSlot": "MORNING",
                     *             "remainingQuota": 6
                     *           },
                     *           "reason": "当日有号"
                     *         }
                     *       ],
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DoctorMatch"][];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    registerPatient: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用；区分大小写，不做自动归一化，仅允许 ASCII 字母、数字、下划线和连字符 */
                "Idempotency-Key": string;
            };
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "sessionId": "701",
                 *       "scheduleId": "401",
                 *       "confirmed": true
                 *     }
                 */
                "application/json": components["schemas"]["BookingRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "registrationId": "501",
                     *         "patientId": "101",
                     *         "scheduleId": "401",
                     *         "encounterId": "601",
                     *         "sessionId": "701",
                     *         "status": "BOOKED"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RegistrationDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    registrationDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 挂号编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "registrationId": "501",
                     *         "patientId": "101",
                     *         "scheduleId": "401",
                     *         "encounterId": "601",
                     *         "sessionId": "701",
                     *         "status": "BOOKED"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RegistrationDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    encounterSummary: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 就诊编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "encounterId": "601",
                     *         "chiefComplaint": "咳嗽两天",
                     *         "symptoms": [
                     *           "咳嗽"
                     *         ],
                     *         "duration": "两天",
                     *         "recommendedDepartmentId": "301"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["TriageSummaryDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            /** @description 就诊存在但无导诊摘要，无响应体，医生可手动录入 */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    suggestDiagnosis: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "chiefComplaint": "咳嗽两天",
                 *       "presentIllness": "干咳两天",
                 *       "treatmentHistory": "未治疗",
                 *       "physicalExamination": "待补充",
                 *       "vitalSigns": [
                 *         {
                 *           "name": "体温",
                 *           "value": "36.5",
                 *           "unit": "℃"
                 *         }
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["ClinicalInfoDTO"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": [
                     *         {
                     *           "diagnosisCode": "DEMO01",
                     *           "diagnosisName": "模拟诊断",
                     *           "reason": "演示主诉与体征"
                     *         }
                     *       ],
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DiagnosisSuggestion"][];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    listDiagnoses: {
        parameters: {
            query: {
                /** @description 就诊编号 */
                encounterId: string;
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "diagnosisId": "801",
                     *             "encounterId": "601",
                     *             "diagnosisCode": "DEMO01",
                     *             "diagnosisName": "模拟诊断",
                     *             "status": "CONFIRMED"
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["DiagnosisDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    confirmDiagnosis: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "diagnosisCode": "DEMO01",
                 *       "diagnosisName": "模拟诊断",
                 *       "confirmed": true
                 *     }
                 */
                "application/json": components["schemas"]["DiagnosisRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "diagnosisId": "801",
                     *         "encounterId": "601",
                     *         "diagnosisCode": "DEMO01",
                     *         "diagnosisName": "模拟诊断",
                     *         "status": "CONFIRMED"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DiagnosisDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    searchDrugs: {
        parameters: {
            query: {
                /** @description 药品名称或编码 */
                keyword: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": [
                     *         {
                     *           "drugId": "901",
                     *           "drugCode": "TEST01",
                     *           "name": "模拟药物乙",
                     *           "specification": "测试规格",
                     *           "unit": "片"
                     *         }
                     *       ],
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DrugDTO"][];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    recommendDrugs: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "diagnosisId": "801"
                 *     }
                 */
                "application/json": components["schemas"]["DrugRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": [
                     *         {
                     *           "drug": {
                     *             "drugId": "901",
                     *             "drugCode": "TEST01",
                     *             "name": "模拟药物乙",
                     *             "specification": "测试规格",
                     *             "unit": "片"
                     *           },
                     *           "reason": "模拟知识库条目"
                     *         }
                     *       ],
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["DrugMatch"][];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    checkSafety: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "diagnosisId": "801",
                 *       "items": [
                 *         {
                 *           "drugId": "901",
                 *           "drugName": "模拟药物乙",
                 *           "dosage": "示例剂量",
                 *           "frequency": "示例频次",
                 *           "route": "示例途径",
                 *           "duration": "示例疗程",
                 *           "quantity": "2.00",
                 *           "unit": "片"
                 *         }
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["ItemsRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "risk": "UNKNOWN",
                     *         "findings": [
                     *           "资料待补充"
                     *         ]
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["SafetyResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    draftPrescription: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "diagnosisId": "801"
                 *     }
                 */
                "application/json": components["schemas"]["DrugRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "prescriptionId": "1001",
                     *         "encounterId": "601",
                     *         "doctorId": "201",
                     *         "diagnosisId": "801",
                     *         "status": "DRAFT",
                     *         "items": [
                     *           {
                     *             "drugId": "901",
                     *             "drugName": "模拟药物乙",
                     *             "dosage": "示例剂量",
                     *             "frequency": "示例频次",
                     *             "route": "示例途径",
                     *             "duration": "示例疗程",
                     *             "quantity": "2.00",
                     *             "unit": "片"
                     *           }
                     *         ],
                     *         "version": 1
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["PrescriptionDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    prescriptionDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 处方编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "prescriptionId": "1001",
                     *         "encounterId": "601",
                     *         "doctorId": "201",
                     *         "diagnosisId": "801",
                     *         "status": "DRAFT",
                     *         "items": [
                     *           {
                     *             "drugId": "901",
                     *             "drugName": "模拟药物乙",
                     *             "dosage": "示例剂量",
                     *             "frequency": "示例频次",
                     *             "route": "示例途径",
                     *             "duration": "示例疗程",
                     *             "quantity": "2.00",
                     *             "unit": "片"
                     *           }
                     *         ],
                     *         "version": 1
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["PrescriptionDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    editPrescription: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 处方编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "version": 1,
                 *       "items": [
                 *         {
                 *           "drugId": "901",
                 *           "drugName": "模拟药物乙",
                 *           "dosage": "示例剂量",
                 *           "frequency": "示例频次",
                 *           "route": "示例途径",
                 *           "duration": "示例疗程",
                 *           "quantity": "2.00",
                 *           "unit": "片"
                 *         }
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["EditPrescription"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "prescriptionId": "1001",
                     *         "encounterId": "601",
                     *         "doctorId": "201",
                     *         "diagnosisId": "801",
                     *         "status": "DRAFT",
                     *         "items": [
                     *           {
                     *             "drugId": "901",
                     *             "drugName": "模拟药物乙",
                     *             "dosage": "示例剂量",
                     *             "frequency": "示例频次",
                     *             "route": "示例途径",
                     *             "duration": "示例疗程",
                     *             "quantity": "2.00",
                     *             "unit": "片"
                     *           }
                     *         ],
                     *         "version": 2
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["PrescriptionDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    confirmPrescription: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path: {
                /** @description 处方编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "version": 1,
                 *       "confirmed": true
                 *     }
                 */
                "application/json": components["schemas"]["ConfirmRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "prescriptionId": "1001",
                     *         "encounterId": "601",
                     *         "doctorId": "201",
                     *         "diagnosisId": "801",
                     *         "status": "CONFIRMED",
                     *         "items": [
                     *           {
                     *             "drugId": "901",
                     *             "drugName": "模拟药物乙",
                     *             "dosage": "示例剂量",
                     *             "frequency": "示例频次",
                     *             "route": "示例途径",
                     *             "duration": "示例疗程",
                     *             "quantity": "2.00",
                     *             "unit": "片"
                     *           }
                     *         ],
                     *         "version": 1,
                     *         "confirmedAt": "2027-01-05T09:30:00+08:00"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["PrescriptionDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    listPrescriptions: {
        parameters: {
            query: {
                /** @description 就诊编号 */
                encounterId: string;
                /** @description 状态 */
                status?: components["schemas"]["PrescriptionStatus"];
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "prescriptionId": "1001",
                     *             "encounterId": "601",
                     *             "doctorId": "201",
                     *             "diagnosisId": "801",
                     *             "status": "DRAFT",
                     *             "items": [
                     *               {
                     *                 "drugId": "901",
                     *                 "drugName": "模拟药物乙",
                     *                 "dosage": "示例剂量",
                     *                 "frequency": "示例频次",
                     *                 "route": "示例途径",
                     *                 "duration": "示例疗程",
                     *                 "quantity": "2.00",
                     *                 "unit": "片"
                     *               }
                     *             ],
                     *             "version": 1
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["PrescriptionDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    healthProfile: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 患者编号 */
                patientId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "patientId": "101",
                     *         "pastHistory": "患者自述无特殊病史",
                     *         "allergies": [
                     *           "模拟过敏原"
                     *         ],
                     *         "currentMedications": [
                     *           "模拟药物甲"
                     *         ]
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["HealthProfileDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    createWorkflow: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "intent": "记录本次就诊"
                 *     }
                 */
                "application/json": components["schemas"]["WorkflowRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "workflowId": "1301",
                     *         "encounterId": "601",
                     *         "steps": [
                     *           "汇总临床资料"
                     *         ],
                     *         "status": "READY"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["WorkflowResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    executeWorkflow: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path: {
                /** @description 流程编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "workflowId": "1301",
                     *         "encounterId": "601",
                     *         "steps": [
                     *           "汇总临床资料"
                     *         ],
                     *         "status": "RUNNING"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["WorkflowResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    workflowDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 流程编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "workflowId": "1301",
                     *         "encounterId": "601",
                     *         "steps": [
                     *           "汇总临床资料"
                     *         ],
                     *         "status": "READY"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["WorkflowResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    generateNote: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "workflowId": "1301",
                 *       "clinicalInfo": {
                 *         "encounterId": "601",
                 *         "chiefComplaint": "咳嗽两天",
                 *         "presentIllness": "干咳两天",
                 *         "treatmentHistory": "未治疗",
                 *         "physicalExamination": "待补充",
                 *         "vitalSigns": [
                 *           {
                 *             "name": "体温",
                 *             "value": "36.5",
                 *             "unit": "℃"
                 *           }
                 *         ]
                 *       },
                 *       "prescriptionIds": [
                 *         "1001"
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["NoteRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "noteId": "1401",
                     *         "encounterId": "601",
                     *         "content": "模拟诊疗记录"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["NoteResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    extractRecord: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "text": "患者咳嗽两天"
                 *     }
                 */
                "application/json": components["schemas"]["ExtractionRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "encounterId": "601",
                     *         "chiefComplaint": "咳嗽两天",
                     *         "presentIllness": "干咳两天",
                     *         "treatmentHistory": "未治疗",
                     *         "physicalExamination": "待补充",
                     *         "vitalSigns": [
                     *           {
                     *             "name": "体温",
                     *             "value": "36.5",
                     *             "unit": "℃"
                     *           }
                     *         ]
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["ClinicalInfoDTO"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    draftRecord: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "encounterId": "601",
                 *       "noteId": "1401",
                 *       "clinicalInfo": {
                 *         "encounterId": "601",
                 *         "chiefComplaint": "咳嗽两天",
                 *         "presentIllness": "干咳两天",
                 *         "treatmentHistory": "未治疗",
                 *         "physicalExamination": "待补充",
                 *         "vitalSigns": [
                 *           {
                 *             "name": "体温",
                 *             "value": "36.5",
                 *             "unit": "℃"
                 *           }
                 *         ]
                 *       },
                 *       "diagnosisIds": [
                 *         "801"
                 *       ],
                 *       "prescriptionIds": [
                 *         "1001"
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["RecordDraftRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "summary": {
                     *           "recordId": "1101",
                     *           "encounterId": "601",
                     *           "patientId": "101",
                     *           "doctorId": "201",
                     *           "status": "DRAFT",
                     *           "version": 1
                     *         },
                     *         "clinicalInfo": {
                     *           "encounterId": "601",
                     *           "chiefComplaint": "咳嗽两天",
                     *           "presentIllness": "干咳两天",
                     *           "treatmentHistory": "未治疗",
                     *           "physicalExamination": "待补充",
                     *           "vitalSigns": [
                     *             {
                     *               "name": "体温",
                     *               "value": "36.5",
                     *               "unit": "℃"
                     *             }
                     *           ]
                     *         },
                     *         "diagnoses": [
                     *           {
                     *             "diagnosisId": "801",
                     *             "encounterId": "601",
                     *             "diagnosisCode": "DEMO01",
                     *             "diagnosisName": "模拟诊断",
                     *             "status": "CONFIRMED"
                     *           }
                     *         ],
                     *         "prescriptions": [
                     *           {
                     *             "prescriptionId": "1001",
                     *             "encounterId": "601",
                     *             "doctorId": "201",
                     *             "diagnosisId": "801",
                     *             "status": "CONFIRMED",
                     *             "items": [
                     *               {
                     *                 "drugId": "901",
                     *                 "drugName": "模拟药物乙",
                     *                 "dosage": "示例剂量",
                     *                 "frequency": "示例频次",
                     *                 "route": "示例途径",
                     *                 "duration": "示例疗程",
                     *                 "quantity": "2.00",
                     *                 "unit": "片"
                     *               }
                     *             ],
                     *             "version": 1,
                     *             "confirmedAt": "2027-01-05T09:30:00+08:00"
                     *           }
                     *         ],
                     *         "assessment": "模拟诊疗意见"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RecordResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    recordDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 病历编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "summary": {
                     *           "recordId": "1101",
                     *           "encounterId": "601",
                     *           "patientId": "101",
                     *           "doctorId": "201",
                     *           "status": "DRAFT",
                     *           "version": 1
                     *         },
                     *         "clinicalInfo": {
                     *           "encounterId": "601",
                     *           "chiefComplaint": "咳嗽两天",
                     *           "presentIllness": "干咳两天",
                     *           "treatmentHistory": "未治疗",
                     *           "physicalExamination": "待补充",
                     *           "vitalSigns": [
                     *             {
                     *               "name": "体温",
                     *               "value": "36.5",
                     *               "unit": "℃"
                     *             }
                     *           ]
                     *         },
                     *         "diagnoses": [
                     *           {
                     *             "diagnosisId": "801",
                     *             "encounterId": "601",
                     *             "diagnosisCode": "DEMO01",
                     *             "diagnosisName": "模拟诊断",
                     *             "status": "CONFIRMED"
                     *           }
                     *         ],
                     *         "prescriptions": [
                     *           {
                     *             "prescriptionId": "1001",
                     *             "encounterId": "601",
                     *             "doctorId": "201",
                     *             "diagnosisId": "801",
                     *             "status": "CONFIRMED",
                     *             "items": [
                     *               {
                     *                 "drugId": "901",
                     *                 "drugName": "模拟药物乙",
                     *                 "dosage": "示例剂量",
                     *                 "frequency": "示例频次",
                     *                 "route": "示例途径",
                     *                 "duration": "示例疗程",
                     *                 "quantity": "2.00",
                     *                 "unit": "片"
                     *               }
                     *             ],
                     *             "version": 1,
                     *             "confirmedAt": "2027-01-05T09:30:00+08:00"
                     *           }
                     *         ],
                     *         "assessment": "模拟诊疗意见"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RecordResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
    editRecord: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 病历编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "version": 1,
                 *       "clinicalInfo": {
                 *         "encounterId": "601",
                 *         "chiefComplaint": "咳嗽两天",
                 *         "presentIllness": "干咳两天",
                 *         "treatmentHistory": "未治疗",
                 *         "physicalExamination": "待补充",
                 *         "vitalSigns": [
                 *           {
                 *             "name": "体温",
                 *             "value": "36.5",
                 *             "unit": "℃"
                 *           }
                 *         ]
                 *       },
                 *       "assessment": "模拟诊疗意见",
                 *       "prescriptionIds": [
                 *         "1001"
                 *       ]
                 *     }
                 */
                "application/json": components["schemas"]["RecordEdit"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "summary": {
                     *           "recordId": "1101",
                     *           "encounterId": "601",
                     *           "patientId": "101",
                     *           "doctorId": "201",
                     *           "status": "DRAFT",
                     *           "version": 2
                     *         },
                     *         "clinicalInfo": {
                     *           "encounterId": "601",
                     *           "chiefComplaint": "咳嗽两天",
                     *           "presentIllness": "干咳两天",
                     *           "treatmentHistory": "未治疗",
                     *           "physicalExamination": "待补充",
                     *           "vitalSigns": [
                     *             {
                     *               "name": "体温",
                     *               "value": "36.5",
                     *               "unit": "℃"
                     *             }
                     *           ]
                     *         },
                     *         "diagnoses": [
                     *           {
                     *             "diagnosisId": "801",
                     *             "encounterId": "601",
                     *             "diagnosisCode": "DEMO01",
                     *             "diagnosisName": "模拟诊断",
                     *             "status": "CONFIRMED"
                     *           }
                     *         ],
                     *         "prescriptions": [
                     *           {
                     *             "prescriptionId": "1001",
                     *             "encounterId": "601",
                     *             "doctorId": "201",
                     *             "diagnosisId": "801",
                     *             "status": "CONFIRMED",
                     *             "items": [
                     *               {
                     *                 "drugId": "901",
                     *                 "drugName": "模拟药物乙",
                     *                 "dosage": "示例剂量",
                     *                 "frequency": "示例频次",
                     *                 "route": "示例途径",
                     *                 "duration": "示例疗程",
                     *                 "quantity": "2.00",
                     *                 "unit": "片"
                     *               }
                     *             ],
                     *             "version": 2,
                     *             "confirmedAt": "2027-01-05T09:30:00+08:00"
                     *           }
                     *         ],
                     *         "assessment": "模拟诊疗意见"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RecordResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    archiveRecord: {
        parameters: {
            query?: never;
            header: {
                /** @description 一次业务操作唯一键，重试复用 */
                "Idempotency-Key": string;
            };
            path: {
                /** @description 病历编号 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                /**
                 * @example {
                 *       "version": 1,
                 *       "confirmed": true
                 *     }
                 */
                "application/json": components["schemas"]["ConfirmRequest"];
            };
        };
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "summary": {
                     *           "recordId": "1101",
                     *           "encounterId": "601",
                     *           "patientId": "101",
                     *           "doctorId": "201",
                     *           "status": "ARCHIVED",
                     *           "version": 1,
                     *           "archivedAt": "2027-01-05T10:00:00+08:00"
                     *         },
                     *         "clinicalInfo": {
                     *           "encounterId": "601",
                     *           "chiefComplaint": "咳嗽两天",
                     *           "presentIllness": "干咳两天",
                     *           "treatmentHistory": "未治疗",
                     *           "physicalExamination": "待补充",
                     *           "vitalSigns": [
                     *             {
                     *               "name": "体温",
                     *               "value": "36.5",
                     *               "unit": "℃"
                     *             }
                     *           ]
                     *         },
                     *         "diagnoses": [
                     *           {
                     *             "diagnosisId": "801",
                     *             "encounterId": "601",
                     *             "diagnosisCode": "DEMO01",
                     *             "diagnosisName": "模拟诊断",
                     *             "status": "CONFIRMED"
                     *           }
                     *         ],
                     *         "prescriptions": [
                     *           {
                     *             "prescriptionId": "1001",
                     *             "encounterId": "601",
                     *             "doctorId": "201",
                     *             "diagnosisId": "801",
                     *             "status": "CONFIRMED",
                     *             "items": [
                     *               {
                     *                 "drugId": "901",
                     *                 "drugName": "模拟药物乙",
                     *                 "dosage": "示例剂量",
                     *                 "frequency": "示例频次",
                     *                 "route": "示例途径",
                     *                 "duration": "示例疗程",
                     *                 "quantity": "2.00",
                     *                 "unit": "片"
                     *               }
                     *             ],
                     *             "version": 1,
                     *             "confirmedAt": "2027-01-05T09:30:00+08:00"
                     *           }
                     *         ],
                     *         "assessment": "模拟诊疗意见"
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: components["schemas"]["RecordResult"];
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
            502: components["responses"]["Error502"];
            504: components["responses"]["Error504"];
        };
    };
    listRecords: {
        parameters: {
            query: {
                /** @description 患者编号 */
                patientId: string;
                /** @description 就诊编号 */
                encounterId?: string;
                /** @description 状态 */
                status?: components["schemas"]["RecordStatus"];
                /** @description 页码 */
                pageNum?: number;
                /** @description 分页大小 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 成功 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    /**
                     * @example {
                     *       "code": 0,
                     *       "message": "操作成功",
                     *       "data": {
                     *         "records": [
                     *           {
                     *             "recordId": "1101",
                     *             "encounterId": "601",
                     *             "patientId": "101",
                     *             "doctorId": "201",
                     *             "status": "DRAFT",
                     *             "version": 1
                     *           }
                     *         ],
                     *         "total": 1,
                     *         "pageNum": 1,
                     *         "pageSize": 20
                     *       },
                     *       "traceId": "test-trace-001"
                     *     }
                     */
                    "application/json": {
                        /**
                         * Format: int32
                         * @example 0
                         * @enum {integer}
                         */
                        code: 0;
                        /** @example 操作成功 */
                        message: string;
                        data: {
                            records: components["schemas"]["MedicalRecordSummaryDTO"][];
                            /**
                             * Format: int32
                             * @example 1
                             */
                            total: number;
                            /**
                             * Format: int32
                             * @example 1
                             */
                            pageNum: number;
                            /**
                             * Format: int32
                             * @example 20
                             */
                            pageSize: number;
                        };
                        /** @example test-trace-001 */
                        traceId: string;
                    };
                };
            };
            400: components["responses"]["Error400"];
            401: components["responses"]["Error401"];
            403: components["responses"]["Error403"];
            404: components["responses"]["Error404"];
            409: components["responses"]["Error409"];
            422: components["responses"]["Error422"];
        };
    };
}
