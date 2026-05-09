export type PersonOnpeMessageType =
  | "there_is_no_information"
  | "there_is_no_information2"
  | "press_button_to_cotinue"
  | "criterios_no_valid"
  | "select_orga_and_press_button"
  | "select_one_politic_org";

export const getPersonOnpeMessages = (): { [key in PersonOnpeMessageType]: string } => {
  return {
    there_is_no_information: "personaje.there_is_no_information",
    there_is_no_information2: "personaje.there_is_no_information2",
    press_button_to_cotinue: "personaje.press_button_to_cotinue",
    criterios_no_valid: "personaje.criterios_no_valid",
    select_orga_and_press_button: "personaje.select_orga_and_press_button",
    select_one_politic_org: "personaje.select_one_politic_org",
  };
};
