import { useState } from 'react'
import { Checkbox, Col, Form, Input, InputNumber, Row, Select } from 'antd'
import type { Category } from '@/features/categories'
import type { Ward } from '@/features/wards'
import { Button } from '@/shared/ui/Button'
import { Modal } from '@/shared/ui/Modal'
import { bodyOf, codeOf, formValuesOf, type ScenarioForm, type ScenarioFormValues } from '../model/scenarioForm'
import type { CreateScenarioBody, UpdateScenarioBody } from '../model/types'
import { WardPicker } from './WardPicker'

type Props = {
  /** Có `id` là sửa kịch bản đó, không có là thêm kịch bản mới. */
  id?: string
  initial: ScenarioForm
  contexts: Category[]
  vehicleTypes: Category[]
  wards: Ward[]
  busy: boolean
  onClose: () => void
  onCreate: (body: CreateScenarioBody) => void
  onUpdate: (id: string, body: UpdateScenarioBody) => void
}

const CODE_PATTERN = /^[a-z][a-z0-9_]*$/

/** Trang gắn `key` mới mỗi lần mở, nên form luôn bắt đầu từ `initial`. */
export function ScenarioFormModal({
  id,
  initial,
  contexts,
  vehicleTypes,
  wards,
  busy,
  onClose,
  onCreate,
  onUpdate,
}: Props) {
  const [form] = Form.useForm<ScenarioForm>()
  /** Người dùng đã tự gõ mã thì thôi tự sinh, không giật mã họ vừa sửa. */
  const [codeTouched, setCodeTouched] = useState(false)
  const creating = id === undefined

  const onFinish = (values: ScenarioFormValues) => {
    const body = bodyOf(formValuesOf(initial, values))
    if (creating) onCreate(body)
    else onUpdate(id, body)
  }

  /** Mã tự sinh từ tên khi thêm mới. Sửa kịch bản thì giữ nguyên mã cũ. */
  const onValuesChange = (changed: Partial<ScenarioForm>) => {
    if (changed.code !== undefined) setCodeTouched(true)
    if (changed.name !== undefined && creating && !codeTouched)
      form.setFieldValue('code', codeOf(changed.name))
  }

  return (
    <Modal
      open
      title={creating ? 'Thêm kịch bản' : 'Sửa kịch bản'}
      onClose={onClose}
      footer={
        <>
          <Button tone="ghost" onClick={onClose} disabled={busy}>
            Hủy
          </Button>
          <Button tone="primary" type="submit" form="scenario-form" loading={busy}>
            Lưu
          </Button>
        </>
      }
    >
      <Form
        id="scenario-form"
        form={form}
        layout="vertical"
        requiredMark={false}
        initialValues={initial}
        onFinish={onFinish}
        onValuesChange={onValuesChange}
      >
        <Row gutter={16}>
          <Col span={12}>
            <Form.Item
              name="name"
              label="Tên kịch bản"
              rules={[
                { required: true, message: 'Nhập tên kịch bản.' },
                { max: 200, message: 'Tên dài quá 200 ký tự.' },
              ]}
            >
              <Input placeholder="Ví dụ: Ngày mưa cao điểm" />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="code"
              label="Mã"
              extra={creating ? 'Tự sinh từ tên, sửa được.' : undefined}
              rules={[
                { required: true, message: 'Nhập mã kịch bản.' },
                {
                  pattern: CODE_PATTERN,
                  message: 'Mã chỉ gồm chữ thường, số và gạch dưới, bắt đầu bằng chữ cái.',
                },
                { max: 50, message: 'Mã dài quá 50 ký tự.' },
              ]}
            >
              <Input />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="context_code"
              label="Bối cảnh"
              rules={[{ required: true, message: 'Chọn bối cảnh của kịch bản.' }]}
            >
              <Select
                placeholder="Chọn bối cảnh"
                options={contexts.map((context) => ({ value: context.code, label: context.name }))}
              />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="trip_count"
              label="Số cuốc cả ngày"
              rules={[{ required: true, message: 'Nhập số cuốc cả ngày.' }]}
            >
              {/* Giá trị vẫn là chuỗi để dùng chung `bodyOf` với phần còn lại của form. */}
              <InputNumber<string>
                stringMode
                min="0"
                max="10000000"
                step="100"
                className="w-full!"
              />
            </Form.Item>
          </Col>
        </Row>

        <Form.Item name="description" label="Mô tả" rules={[{ max: 1000, message: 'Mô tả dài quá 1000 ký tự.' }]}>
          <Input.TextArea rows={2} />
        </Form.Item>

        <Form.Item name="is_active" valuePropName="checked">
          <Checkbox>Sử dụng kịch bản này</Checkbox>
        </Form.Item>

        <Form.Item label="Số xe mỗi loại" extra="Để trống hoặc 0 là không có loại xe đó.">
          <Row gutter={16}>
            {vehicleTypes.map((type) => (
              <Col span={8} key={type.code}>
                <Form.Item name={['counts', type.code]} label={type.name} noStyle={false}>
                  <InputNumber<string> stringMode min="0" className="w-full!" />
                </Form.Item>
              </Col>
            ))}
          </Row>
        </Form.Item>

        <Form.Item name="ward_ids" label="Vùng áp dụng">
          <WardPicker wards={wards} emptyMeans="Chưa chọn phường nào: kịch bản áp cho cả Hà Nội." />
        </Form.Item>
      </Form>
    </Modal>
  )
}
