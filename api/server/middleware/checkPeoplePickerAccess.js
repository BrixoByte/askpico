const { createPeoplePickerAccess } = require('@pico/api');
const { getRoleByName } = require('~/models');

const checkPeoplePickerAccess = createPeoplePickerAccess({ getRoleByName });

module.exports = {
  checkPeoplePickerAccess,
};
