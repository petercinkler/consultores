import { Role } from './auth.models';

export function roleLabel(role: Role): string {
  switch (role) {
    case 'ADMIN':
      return $localize`:@@role.admin:Administrador`;
    case 'MANAGER':
      return $localize`:@@role.manager:Jefe de proyecto`;
    case 'CONTRACTOR':
      return $localize`:@@role.contractor:Consultor`;
  }
}
