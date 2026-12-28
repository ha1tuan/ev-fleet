"""Mã HTTP cho lỗi của kịch bản.

`ScenarioNotFoundError` và `ScenarioEventNotFoundError` tự thành 404, `ScenarioCodeTakenError`
tự thành 409, vì chúng kế thừa `NotFoundError` và `ConflictError`.
"""

from core.domain.scenario.errors import (
    ScenarioContextInvalidError,
    ScenarioEventTargetInvalidError,
    ScenarioEventTimeInvalidError,
    ScenarioEventTypeInvalidError,
    ScenarioVehicleTypeInvalidError,
    ScenarioWardInvalidError,
)
from core.domain.shared.errors import DomainError

SCENARIO_ERRORS: dict[type[DomainError], int] = {
    ScenarioContextInvalidError: 400,
    ScenarioVehicleTypeInvalidError: 400,
    ScenarioWardInvalidError: 400,
    ScenarioEventTypeInvalidError: 400,
    ScenarioEventTimeInvalidError: 400,
    ScenarioEventTargetInvalidError: 400,
}
