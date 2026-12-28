"""Lỗi nghiệp vụ của kịch bản mô phỏng và sự kiện trong kịch bản."""

from core.domain.shared.errors import ConflictError, DomainError, NotFoundError


class ScenarioNotFoundError(NotFoundError):
    code = "SCENARIO_NOT_FOUND"
    message = "Không tìm thấy kịch bản."


class ScenarioCodeTakenError(ConflictError):
    code = "SCENARIO_CODE_TAKEN"
    message = "Mã kịch bản này đã có rồi."


class ScenarioContextInvalidError(DomainError):
    code = "SCENARIO_CONTEXT_INVALID"
    message = "Bối cảnh không có trong danh mục."


class ScenarioVehicleTypeInvalidError(DomainError):
    code = "SCENARIO_VEHICLE_TYPE_INVALID"
    message = "Loại xe không có trong danh mục."


class ScenarioWardInvalidError(DomainError):
    code = "SCENARIO_WARD_INVALID"
    message = "Có xã, phường không tồn tại trong vùng đã chọn."


class ScenarioEventNotFoundError(NotFoundError):
    code = "SCENARIO_EVENT_NOT_FOUND"
    message = "Không tìm thấy sự kiện của kịch bản."


class ScenarioEventTypeInvalidError(DomainError):
    code = "SCENARIO_EVENT_TYPE_INVALID"
    message = "Loại sự kiện không có trong danh mục."


class ScenarioEventTimeInvalidError(DomainError):
    code = "SCENARIO_EVENT_TIME_INVALID"
    message = "Giờ kết thúc phải sau giờ bắt đầu."


class ScenarioEventTargetInvalidError(DomainError):
    code = "SCENARIO_EVENT_TARGET_INVALID"
    message = "Sự kiện này không khai đúng trạm hoặc hệ số nhân."
