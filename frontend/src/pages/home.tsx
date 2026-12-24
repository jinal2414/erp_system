import { useState } from "react";
import Head from "next/head";
import { AppShell, Burger, Card, Group, NavLink, SimpleGrid, Text, Title } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconDashboard, IconPackage, IconShoppingCart, IconUsers } from "@tabler/icons-react";

const NAV_ITEMS = [
  { label: "Dashboard", icon: IconDashboard },
  { label: "Orders", icon: IconShoppingCart },
  { label: "Inventory", icon: IconPackage },
  { label: "Customers", icon: IconUsers },
];

export default function HomePage() {
  const [opened, { toggle }] = useDisclosure();
  const [active, setActive] = useState("Dashboard");

  return (
    <>
      <Head>
        <title>ERP System - Dashboard</title>
      </Head>

      <AppShell
        header={{ height: 60 }}
        navbar={{ width: 220, breakpoint: "sm", collapsed: { mobile: !opened } }}
        padding="md"
        bg="gray.0"
      >
        <AppShell.Header>
          <Group h="100%" px="md" justify="space-between">
            <Group>
              <Burger opened={opened} onClick={toggle} hiddenFrom="sm" size="sm" />
              <Title order={4} c="blue.7">
                ERP System
              </Title>
            </Group>
            <Text size="sm" fw={500}>
              Admin
            </Text>
          </Group>
        </AppShell.Header>

        <AppShell.Navbar p="sm">
          {NAV_ITEMS.map(({ label, icon: Icon }) => (
            <NavLink
              key={label}
              label={label}
              leftSection={<Icon size={18} stroke={1.6} />}
              active={active === label}
              onClick={() => setActive(label)}
            />
          ))}
        </AppShell.Navbar>

        <AppShell.Main>
          <Title order={3} mb="md">
            {active}
          </Title>

          <SimpleGrid cols={{ base: 1, sm: 2, md: 4 }} spacing="md" mb="md">
            <Card withBorder p="md" radius="md">
              <Text size="xs" c="dimmed">Revenue</Text>
              <Text size="xl" fw={700}>$0</Text>
            </Card>
            <Card withBorder p="md" radius="md">
              <Text size="xs" c="dimmed">Orders</Text>
              <Text size="xl" fw={700}>0</Text>
            </Card>
            <Card withBorder p="md" radius="md">
              <Text size="xs" c="dimmed">Customers</Text>
              <Text size="xl" fw={700}>0</Text>
            </Card>
            <Card withBorder p="md" radius="md">
              <Text size="xs" c="dimmed">Inventory</Text>
              <Text size="xl" fw={700}>0</Text>
            </Card>
          </SimpleGrid>

          <Card withBorder p="md" radius="md" mih={240}>
            <Title order={5} mb="xs">
              {active} Overview
            </Title>
            <Text size="sm" c="dimmed">
              Content area for {active.toLowerCase()}.
            </Text>
          </Card>
        </AppShell.Main>
      </AppShell>
    </>
  );
}
