package kz.worktrack.attendance;

import jakarta.validation.constraints.Size;

record ApproveRequest(@Size(max = 500) String comment) {
}
