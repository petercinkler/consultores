package cl.consultores.timesheet;

import cl.consultores.shared.web.BusinessRuleException;

/** A timesheet business rule was broken. Codes start with {@code timesheet.} */
public class TimesheetRuleException extends BusinessRuleException {

    public TimesheetRuleException(String code, String message) {
        super(code, message);
    }
}
