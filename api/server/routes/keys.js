const express = require('express');
const { requireAdmin } = require('@librechat/api');
const { updateUserKey, deleteUserKey, getUserKeyExpiry } = require('~/models');
const { configMiddleware, requireJwtAuth } = require('~/server/middleware');

const router = express.Router();

router.put('/', requireJwtAuth, requireAdmin, configMiddleware, async (req, res) => {
  if (req.body == null || typeof req.body !== 'object') {
    return res.status(400).send({ error: 'Invalid request body.' });
  }
  const { name, value, expiresAt } = req.body;
  await updateUserKey({
    userId: req.user.id,
    name,
    value,
    expiresAt,
    writeFormat: req.config?.credentials?.writeFormat,
  });
  res.status(201).send();
});

router.delete('/:name', requireJwtAuth, requireAdmin, async (req, res) => {
  const { name } = req.params;
  await deleteUserKey({ userId: req.user.id, name });
  res.status(204).send();
});

router.delete('/', requireJwtAuth, requireAdmin, async (req, res) => {
  const { all } = req.query;

  if (all !== 'true') {
    return res.status(400).send({ error: 'Specify either all=true to delete.' });
  }

  await deleteUserKey({ userId: req.user.id, all: true });

  res.status(204).send();
});

router.get('/', requireJwtAuth, requireAdmin, async (req, res) => {
  const { name } = req.query;
  const response = await getUserKeyExpiry({ userId: req.user.id, name });
  res.status(200).send(response);
});

module.exports = router;
