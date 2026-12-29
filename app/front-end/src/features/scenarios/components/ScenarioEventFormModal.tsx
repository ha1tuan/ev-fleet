import { useState } from 'react'
import { Checkbox, Col, Form, Input, InputNumber, Row, Select, TimePicker } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import type { Category } from '@/features/categories'
import { listStations, stationName as nameOf } from '@/features/stations'
import type { Ward } from '@/features/wards'
import { Button } from '@/shared/ui/Button'
import { Modal } from '@/shared/ui/Modal'
import {
  eventBodyOf,
  eventValuesOf,
  fieldsFor,
  type ScenarioEventForm,
  type ScenarioEventFormValues,
} from '../model/eventForm'
import type { CreateScenarioEventBody, UpdateScenarioEventBody } from '../model/types'
import { WardPicker } from './WardPicker'

type Props = {
  /** Có `id` là sửa sự kiện đó, không có là thêm sự kiện mới. */
  id?: string
  initial: ScenarioEventForm
  /** Tên trạm đang chọn, để không phải gọi API chỉ để hiện một cái tên. */
  stationName?: string
  eventTypes: Category[]
  wards: Ward[]
  busy: boolean
  onClose: () => void
  onCreate: (body: CreateScenarioEventBody) => void
  onUpdate: (id: string, body: UpdateScenarioEventBody) => void
}

const CLOCK = 'HH:mm'

/** `TimePicker` làm việc với dayjs, còn form và API dùng chuỗi `HH:mm`. */
const timeProps = {
  getValueProps: (value: string) => ({ value: value ? dayjs(value, CLOCK) : null }),
  normalize: (value: Dayjs | null) => (value ? value.format(CLOCK) : ''),
}

/** Trang gắn `key` mới mỗi lần mở, nên form luôn bắt đầu từ `initial`. */
export function ScenarioEventFormModal({
  id,
  initial,
  stationName,
  eventTypes,
  wards,
  busy,
  onClose,
  onCreate,
  onUpdate,
}: Props) {
  const [form] = Form.useForm<ScenarioEventForm>()
  const [eventType, setEventType] = useState(initial.event_type_code)
  const creating = id === undefined
  const fields = fieldsFor(eventType)

  const onFinish = (values: ScenarioEventFormValues) => {
    const body = eventBodyOf(eventValuesOf(initial, values))
    if (creating) onCreate(body)
    else onUpdate(id, body)
  }

  return (
    <Modal
      open
      size="lg"
      title={creating ? 'Thêm sự kiện' : 'Sửa sự kiện'}
      onClose={onClose}
      footer={
        <>
          <Button tone="ghost" onClick={onClose} disabled={busy}>
            Hủy
          </Button>
          <Button tone="primary" type="submit" form="scenario-event-form" loading={busy}>
            Lưu
          </Button>
        </>
      }
    >
      <Form
        id="scenario-event-form"
        form={form}
        layout="vertical"
        requiredMark={false}
        initialValues={initial}
        onFinish={onFinish}
        onValuesChange={(changed: Partial<ScenarioEventForm>) => {
          if (changed.event_type_code !== undefined) setEventType(changed.event_type_code)
        }}
      >
        <Row gutter={16}>
          <Col span={12}>
            <Form.Item
              name="event_type_code"
              label="Loại sự kiện"
              rules={[{ required: true, message: 'Chọn loại sự kiện.' }]}
            >
              <Select
                placeholder="Chọn loại"
                options={eventTypes.map((type) => ({ value: type.code, label: type.name }))}
              />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="name"
              label="Tên sự kiện"
              extra="Để trống cũng được."
              rules={[{ max: 200, message: 'Tên dài quá 200 ký tự.' }]}
            >
              <Input />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="starts_at"
              label="Bắt đầu"
              extra="Giờ Hà Nội trong ngày mô phỏng."
              rules={[{ required: true, message: 'Chọn giờ bắt đầu.' }]}
              {...timeProps}
            >
              <TimePicker format={CLOCK} minuteStep={5} needConfirm={false} className="w-full!" />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              name="ends_at"
              label="Kết thúc"
              extra="Qua nửa đêm thì tách thành hai sự kiện."
              dependencies={['starts_at']}
              rules={[
                { required: true, message: 'Chọn giờ kết thúc.' },
                ({ getFieldValue }) => ({
                  validator: (_rule, value: string) =>
                    !value || value > getFieldValue('starts_at')
                      ? Promise.resolve()
                      : Promise.reject(
                          new Error('Giờ kết thúc phải sau giờ bắt đầu. Qua nửa đêm thì tách làm hai.'),
                        ),
                }),
              ]}
              {...timeProps}
            >
              <TimePicker format={CLOCK} minuteStep={5} needConfirm={false} className="w-full!" />
            </Form.Item>
          </Col>
        </Row>

        {fields.station && (
          <Form.Item
            name="station_id"
            label="Trạm bị ảnh hưởng"
            rules={[{ required: true, message: 'Chọn trạm bị ảnh hưởng.' }]}
          >
            <StationSelect stationName={stationName} />
          </Form.Item>
        )}

        {fields.magnitude && (
          <Form.Item
            name="magnitude"
            label="Hệ số nhân"
            extra="Ví dụ 2 là nhu cầu gấp đôi bình thường."
            rules={[{ required: true, message: 'Nhập hệ số nhân lớn hơn 0.' }]}
          >
            <InputNumber<string> stringMode min="0.01" max="1000" step="0.5" className="w-full!" />
          </Form.Item>
        )}

        {fields.wards && (
          <Form.Item name="ward_ids" label="Phường bị ảnh hưởng">
            <WardPicker
              wards={wards}
              emptyMeans="Chưa chọn phường nào: sự kiện áp cho cả vùng của kịch bản."
            />
          </Form.Item>
        )}

        <Form.Item name="is_active" valuePropName="checked">
          <Checkbox>Bật sự kiện này</Checkbox>
        </Form.Item>
      </Form>
    </Modal>
  )
}

type Option = { value: string; label: string }

/** Trạm nhiều nên không tải hết: gõ chữ, antd gọi API tìm, chọn xong trả về id. */
function StationSelect({
  stationName,
  value,
  onChange,
}: {
  stationName?: string
  value?: string
  onChange?: (id: string) => void
}) {
  const [options, setOptions] = useState<Option[]>(
    value ? [{ value, label: stationName ?? 'Trạm đang chọn' }] : [],
  )
  const [loading, setLoading] = useState(false)

  async function search(text: string) {
    setLoading(true)
    try {
      const page = await listStations({ search: text.trim() || undefined, page_size: 20 })
      setOptions(page.items.map((station) => ({ value: station.id, label: nameOf(station) })))
    } catch {
      setOptions([])
    } finally {
      setLoading(false)
    }
  }

  return (
    <Select
      showSearch
      filterOption={false}
      placeholder="Gõ tên trạm để tìm"
      value={value}
      loading={loading}
      options={options}
      onSearch={(text) => void search(text)}
      onChange={(id: string) => onChange?.(id)}
      notFoundContent={loading ? 'Đang tìm…' : 'Không có trạm nào khớp'}
    />
  )
}
